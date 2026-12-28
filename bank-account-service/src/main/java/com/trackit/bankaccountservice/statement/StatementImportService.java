package com.trackit.bankaccountservice.statement;

import com.trackit.bankaccountservice.dto.StatementImportResponseDTO;
import com.trackit.bankaccountservice.dto.StatementIssueResponseDTO;
import com.trackit.bankaccountservice.dto.StatementUploadResponseDTO;
import com.trackit.bankaccountservice.dto.StatementUploadResponseDTO.AccountChoiceResponseDTO;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.model.AccountType;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.CategorizationStatus;
import com.trackit.bankaccountservice.model.ImportBatch;
import com.trackit.bankaccountservice.model.ImportIssue;
import com.trackit.bankaccountservice.model.ImportStatus;
import com.trackit.bankaccountservice.model.IssueKind;
import com.trackit.bankaccountservice.model.StatementFormat;
import com.trackit.bankaccountservice.model.SamePayment;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.ImportBatchRepository;
import com.trackit.bankaccountservice.repository.ImportIssueRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import com.trackit.bankaccountservice.service.TransactionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Reads a statement file while the request waits. Which bank it's from is told by its header, and its accounts are
 * found by the number in the file, or by what it says instead, or created.
 * A transaction the account already has is skipped, so a file can be imported again, and so can one that overlaps.
 */
@Service
public class StatementImportService {

    private static final Logger log = LoggerFactory.getLogger(StatementImportService.class);
    private static final String UNKNOWN_FILE = "TrackIt doesn't recognise this file. "
            + "It reads the CSV history from Erste, mBank, PKO, ING, Millennium, Pekao, Alior and Revolut.";
    private static final Pattern SAVINGS = Pattern.compile("saving|oszcz", Pattern.CASE_INSENSITIVE);

    private final List<StatementParser> parsers;
    private final BankAccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final ImportBatchRepository batchRepository;
    private final ImportIssueRepository issueRepository;
    private final TransactionService transactionService;
    private final TransactionTemplate inTransaction;

    public StatementImportService(List<StatementParser> parsers, BankAccountRepository accountRepository,
                                  TransactionRepository transactionRepository, ImportBatchRepository batchRepository,
                                  ImportIssueRepository issueRepository, TransactionService transactionService,
                                  TransactionTemplate inTransaction) {
        this.parsers = parsers;
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.batchRepository = batchRepository;
        this.issueRepository = issueRepository;
        this.transactionService = transactionService;
        this.inTransaction = inTransaction;
    }

    /**
     * @param accountId  the account the user said the file is for, null when they weren't asked
     * @param newAccount whether they said it's for one TrackIt doesn't have
     */
    public StatementUploadResponseDTO importStatement(UUID userId, String filename, byte[] file, UUID accountId,
                                                      boolean newAccount) {
        String text = StatementText.decode(file);
        StatementParser parser = parsers.stream().filter(each -> each.recognises(text)).findFirst().orElse(null);
        if (parser == null) return failed(userId, null, filename, UNKNOWN_FILE);

        StatementFormat format = parser.format();
        try {
            List<ParsedStatement> statements = parser.parse(text);
            List<AccountChoiceResponseDTO> choices = accountId != null || newAccount ? List.of() : choices(userId, format, statements);
            if (!choices.isEmpty()) return new StatementUploadResponseDTO(List.of(), choices);

            List<ImportBatch> batches = inTransaction.execute(status -> statements.stream()
                    .map(statement -> save(userId, format, filename, statement, accountId, newAccount)).toList());
            //Rules only fill in what has no category, so the user's own choices stay
            transactionService.reapplyRules(userId);
            return new StatementUploadResponseDTO(batches.stream().map(StatementImportService::toDTO).toList(), List.of());
        } catch (StatementFormatException | IllegalArgumentException e) {
            return failed(userId, format, filename, e.getMessage());
        } catch (RuntimeException e) {
            log.error("Statement import failed - format: {}", format, e);
            return failed(userId, format, filename, "Something went wrong on our side");
        }
    }

    public List<StatementImportResponseDTO> getImports(UUID userId, UUID accountId) {
        List<ImportBatch> batches = accountId == null
                ? batchRepository.findByUserIdOrderByCreatedAtDesc(userId)
                : batchRepository.findByUserIdAndAccount_IdOrderByCreatedAtDesc(userId, accountId);
        return batches.stream().map(StatementImportService::toDTO).toList();
    }

    public List<StatementIssueResponseDTO> getIssues(UUID userId, UUID batchId) {
        batchRepository.findByIdAndUserId(batchId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Import not found: " + batchId));
        return issueRepository.findByBatch_IdOrderByRowNumberAsc(batchId).stream().map(issue -> {
            StatementIssueResponseDTO response = new StatementIssueResponseDTO();
            response.setRowNumber(issue.getRowNumber());
            response.setKind(issue.getKind().name());
            response.setReason(issue.getReason());
            return response;
        }).toList();
    }

    //PKO's files say nothing about the account, so a second one can't be told from the first, unless the file has a
    //transaction that's already there: the balance after it makes that certain.
    private List<AccountChoiceResponseDTO> choices(UUID userId, StatementFormat format, List<ParsedStatement> statements) {
        for (ParsedStatement statement : statements) {
            if (statement.iban() != null || statement.label() != null) continue;
            List<BankAccount> fitting = accountRepository.findByUserIdAndStatementKeyOrderByCreatedAtAsc(userId, statementKey(format, statement));
            if (!fitting.isEmpty() && alreadyIn(fitting, format, statement).isEmpty()) {
                return fitting.stream().map(account -> new AccountChoiceResponseDTO(account.getId().toString(), nameOf(account))).toList();
            }
        }
        return List.of();
    }

    private Optional<BankAccount> alreadyIn(List<BankAccount> accounts, StatementFormat format, ParsedStatement statement) {
        Set<String> keys = statement.rows().stream().filter(row -> row.balanceAfter() != null)
                .map(row -> key(format, row)).collect(Collectors.toSet());
        return accounts.stream().filter(account -> transactionRepository.findExternalIds(account.getId()).stream()
                .anyMatch(keys::contains)).findFirst();
    }

    private static String statementKey(StatementFormat format, ParsedStatement statement) {
        String key = String.join(" ", format.name(), statement.currency(), statement.label() == null ? "" : statement.label()).strip();
        return key.length() > 150 ? key.substring(0, 150) : key;
    }

    private ImportBatch save(UUID userId, StatementFormat format, String filename, ParsedStatement statement,
                             UUID chosen, boolean newAccount) {
        //A balance column that isn't a running balance isn't kept, because it would look like one
        Optional<Set<Integer>> mismatched = BalanceCheck.mismatched(statement.rows());
        boolean balances = mismatched.isPresent();
        BankAccount account = accountFor(userId, format, statement, chosen, newAccount);
        ImportBatch batch = new ImportBatch();
        batch.setUserId(userId);
        batch.setAccount(account);
        batch.setFormat(format);
        batch.setFilename(filename);
        batch.setStatus(ImportStatus.COMPLETED);
        batchRepository.save(batch);

        Set<String> existing = transactionRepository.findExternalIds(account.getId());
        Map<String, Integer> fromBank = fromBank(account, statement.rows());
        Map<String, Integer> seen = new HashMap<>();
        List<Transaction> added = new ArrayList<>();
        int duplicates = 0;
        for (StatementRow row : statement.rows()) {
            //Two rows alike in everything are two transactions, so the second gets its own key
            String key = key(format, row);
            int occurrence = seen.merge(key, 1, Integer::sum);
            String externalId = occurrence == 1 ? key : key + "-" + occurrence;
            if (existing.contains(externalId)) {
                duplicates++;
                continue;
            }
            Transaction transaction = toTransaction(row, account, batch, externalId, balances);
            String payment = SamePayment.key(transaction);
            if (fromBank.getOrDefault(payment, 0) > 0) {
                fromBank.merge(payment, -1, Integer::sum);
                duplicates++;
                continue;
            }
            added.add(transaction);
        }
        transactionRepository.saveAll(added);

        List<ImportIssue> issues = new ArrayList<>();
        statement.failed().forEach(failure -> issues.add(issue(batch, failure.rowNumber(), IssueKind.FAILED, failure.reason())));
        mismatched.orElse(Set.of()).stream().sorted().forEach(rowNumber -> issues.add(issue(batch, rowNumber,
                IssueKind.MISMATCH, "Its balance doesn't follow from the other rows, so a transaction may be missing or misread")));
        issueRepository.saveAll(issues);

        if (balances) updateBalance(account, statement.rows());
        batch.setNewCount(added.size());
        batch.setDuplicateCount(duplicates);
        batch.setFailedCount(statement.failed().size());
        batch.setPendingCount(statement.pending());
        batch.setMismatchCount(mismatched.map(Set::size).orElse(null));
        return batch;
    }

    //How many payments of each kind a connected bank already gave for the days in the file
    private Map<String, Integer> fromBank(BankAccount account, List<StatementRow> rows) {
        Map<String, Integer> payments = new HashMap<>();
        if (rows.isEmpty()) return payments;
        LocalDate first = rows.stream().map(StatementRow::bookedOn).min(Comparator.naturalOrder()).orElseThrow();
        LocalDate last = rows.stream().map(StatementRow::bookedOn).max(Comparator.naturalOrder()).orElseThrow();
        transactionRepository.findByAccount_IdAndBatchIsNullAndManualFalseAndBookingDateBetween(account.getId(), first, last)
                .forEach(each -> payments.merge(SamePayment.key(each), 1, Integer::sum));
        return payments;
    }

    //Found by its number, or by what the file says instead, or created from the file. Its name can be changed later.
    private BankAccount accountFor(UUID userId, StatementFormat format, ParsedStatement statement, UUID chosen, boolean newAccount) {
        Optional<BankAccount> found = statement.iban() != null
                ? accountRepository.findByUserIdAndIban(userId, statement.iban())
                : withoutNumber(userId, format, statement, chosen, newAccount);
        if (found.isPresent()) {
            if (!found.get().getCurrency().equals(statement.currency())) {
                throw new IllegalArgumentException("This file is for an account in another currency than the one with its number");
            }
            if (found.get().getOwnerName() == null) found.get().setOwnerName(statement.owner());
            return found.get();
        }
        BankAccount account = new BankAccount();
        account.setOwnerName(statement.owner());
        account.setUserId(userId);
        account.setIban(statement.iban());
        if (statement.iban() == null) account.setStatementKey(statementKey(format, statement));
        account.setName(newName(format, statement));
        account.setCurrency(statement.currency());
        //A card's statement doesn't say how much it owes, so its balance stays unknown
        boolean savings = statement.label() != null && SAVINGS.matcher(statement.label()).find();
        account.setAccountType(BalanceCheck.looksLikeCard(statement.rows()) ? AccountType.CREDIT
                : savings ? AccountType.SAVINGS : AccountType.CURRENT);
        account.setActive(true);
        return accountRepository.save(account);
    }

    private Optional<BankAccount> withoutNumber(UUID userId, StatementFormat format, ParsedStatement statement, UUID chosen,
                                                boolean newAccount) {
        List<BankAccount> fitting = accountRepository.findByUserIdAndStatementKeyOrderByCreatedAtAsc(userId, statementKey(format, statement));
        //With a name in the file there's nothing to choose
        if (statement.label() != null) return fitting.stream().findFirst();
        if (newAccount) return Optional.empty();
        if (chosen == null) return alreadyIn(fitting, format, statement);
        return Optional.of(fitting.stream().filter(account -> account.getId().equals(chosen)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("This file doesn't fit the chosen account")));
    }

    private static String newName(StatementFormat format, ParsedStatement statement) {
        String name = format.bank() + " " + (statement.label() == null || format == StatementFormat.REVOLUT_CSV
                && statement.label().equalsIgnoreCase("Current") ? "" : statement.label() + " ") + statement.currency();
        if (statement.iban() != null) name += " ··" + statement.iban().substring(statement.iban().length() - 4);
        return name.length() > 100 ? name.substring(0, 100) : name;
    }

    private static String nameOf(BankAccount account) {
        return account.getDisplayName() != null ? account.getDisplayName() : account.getName();
    }

    //The balance at the end of the newest day, unless the account already knows a newer one
    private static void updateBalance(BankAccount account, List<StatementRow> rows) {
        LocalDate newest = rows.getLast().bookedOn();
        if (account.getBalanceUpdatedAt() != null && account.getBalanceUpdatedAt().toLocalDate().isAfter(newest)) return;
        List<StatementRow> lastDay = rows.stream().filter(row -> row.bookedOn().equals(newest)).toList();
        Set<BigDecimal> starts = lastDay.stream().map(row -> row.balanceAfter().subtract(row.amount()).stripTrailingZeros())
                .collect(Collectors.toSet());
        //The day's closing balance is the one no other row of that day starts from
        List<BigDecimal> closing = lastDay.stream().map(StatementRow::balanceAfter)
                .filter(balance -> !starts.contains(balance.stripTrailingZeros())).toList();
        if (closing.size() != 1) return;
        account.setCurrentBalance(closing.getFirst());
        account.setBalanceUpdatedAt(newest.atStartOfDay());
    }

    private static Transaction toTransaction(StatementRow row, BankAccount account, ImportBatch batch, String externalId,
                                             boolean balances) {
        Transaction transaction = new Transaction();
        transaction.setAccount(account);
        transaction.setUserId(account.getUserId());
        transaction.setBatch(batch);
        transaction.setExternalId(externalId);
        transaction.setAmount(row.amount().abs());
        transaction.setDirection(row.amount().signum() < 0 ? TransactionDirection.OUTBOUND : TransactionDirection.INBOUND);
        transaction.setCurrency(account.getCurrency());
        transaction.setBookingDate(row.bookedOn());
        transaction.setValueDate(row.madeOn());
        transaction.setDescription(row.description());
        transaction.setMerchantName(row.counterparty());
        transaction.setCounterpartyAccount(row.counterpartyAccount());
        transaction.setBalanceAfter(balances ? row.balanceAfter() : null);
        transaction.setCategorizationStatus(CategorizationStatus.UNCATEGORIZED);
        transaction.setManual(false);
        return transaction;
    }

    //The same transaction in another export of the same account gets the same key. Row numbers can't be used,
    //because they only count the rows of one file.
    static String key(StatementFormat format, StatementRow row) {
        String text = String.join("|", format.name(), row.bookedOn().toString(), String.valueOf(row.madeOn()),
                row.amount().stripTrailingZeros().toPlainString(),
                row.balanceAfter() == null ? "" : row.balanceAfter().stripTrailingZeros().toPlainString(),
                String.valueOf(row.description()), String.valueOf(row.counterpartyAccount()));
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return "file:" + HexFormat.of().formatHex(hash, 0, 16);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private StatementUploadResponseDTO failed(UUID userId, StatementFormat format, String filename, String reason) {
        ImportBatch batch = new ImportBatch();
        batch.setUserId(userId);
        batch.setFormat(format);
        batch.setFilename(filename);
        batch.setStatus(ImportStatus.FAILED);
        batch.setFailureReason(reason);
        return new StatementUploadResponseDTO(List.of(toDTO(batchRepository.save(batch))), List.of());
    }

    private static ImportIssue issue(ImportBatch batch, int rowNumber, IssueKind kind, String reason) {
        ImportIssue issue = new ImportIssue();
        issue.setBatch(batch);
        issue.setRowNumber(rowNumber);
        issue.setKind(kind);
        issue.setReason(reason);
        return issue;
    }

    private static StatementImportResponseDTO toDTO(ImportBatch batch) {
        StatementImportResponseDTO response = new StatementImportResponseDTO();
        response.setId(batch.getId().toString());
        if (batch.getAccount() != null) {
            response.setAccountId(batch.getAccount().getId().toString());
            response.setAccountName(nameOf(batch.getAccount()));
        }
        response.setFormat(batch.getFormat() == null ? null : batch.getFormat().name());
        response.setFilename(batch.getFilename());
        response.setStatus(batch.getStatus().name());
        response.setNewCount(batch.getNewCount());
        response.setDuplicateCount(batch.getDuplicateCount());
        response.setFailedCount(batch.getFailedCount());
        response.setMismatchCount(batch.getMismatchCount());
        response.setPendingCount(batch.getPendingCount());
        response.setFailureReason(batch.getFailureReason());
        response.setCreatedAt(batch.getCreatedAt() == null ? null : batch.getCreatedAt().toString());
        return response;
    }
}
