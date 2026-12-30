package com.trackit.investmentservice.service;

import com.trackit.investmentservice.csv.BrokerFields;
import com.trackit.investmentservice.csv.MatchedFileParser;
import com.trackit.investmentservice.csv.ParsedFile;
import com.trackit.investmentservice.csv.ParsedTransaction;
import com.trackit.investmentservice.dto.ImportPreviewResponseDTO;
import com.trackit.investmentservice.dto.ImportPreviewResponseDTO.PreviewIssueResponseDTO;
import com.trackit.investmentservice.dto.ImportPreviewResponseDTO.PreviewRowResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.tables.MatchedFile;
import com.trackit.tables.SavedMatches;
import com.trackit.tables.TableException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Files of brokers TrackIt doesn't know: the user says what each column is, and sees what would come of it first. */
@Service
@RequiredArgsConstructor
public class ImportMatchService {

    private static final int SHOWN = 8;
    //Any of these shows that the file has the account's money too
    static final Set<TransactionType> MONEY = Set.of(TransactionType.DEPOSIT, TransactionType.WITHDRAWAL,
            TransactionType.CONVERSION_IN, TransactionType.CONVERSION_OUT);

    private final InvestmentAccountRepository accountRepository;
    private final SavedMatches savedMatches;
    private final MatchedFileParser parser;

    /** @param match what the user chose so far as JSON, null for a file that was just sent */
    public ImportPreviewResponseDTO preview(UUID userId, UUID accountId, byte[] file, String match) {
        InvestmentAccount account = accountRepository.findByIdAndUserId(accountId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account not found: " + accountId));
        MatchedFile matched = read(userId, file, match);
        List<String> missing = BrokerFields.missing(matched);
        ParsedFile parsed = missing.isEmpty() ? parser.parse(matched, account) : new ParsedFile();
        List<ParsedTransaction> transactions = parsed.getTransactions();
        return new ImportPreviewResponseDTO(matched.toDTO(missing), transactions.size(),
                transactions.stream().limit(SHOWN).map(each -> toRow(each, account)).toList(),
                parsed.getIssues().size(),
                parsed.getIssues().stream().limit(SHOWN)
                        .map(issue -> new PreviewIssueResponseDTO(issue.rowNumber(), issue.kind().name(), issue.reason())).toList(),
                !transactions.isEmpty() && transactions.stream().noneMatch(each -> MONEY.contains(each.getTransactionType())));
    }

    private MatchedFile read(UUID userId, byte[] file, String match) {
        return MatchedFile.of(file, savedMatches.read(match), BrokerFields.RULES,
                fingerprint -> savedMatches.find(userId, fingerprint));
    }

    /** The file as the user matched it, refused when something it can't be read without is missing. */
    public MatchedFile complete(UUID userId, byte[] file, String match) {
        MatchedFile matched = read(userId, file, match);
        if (!BrokerFields.missing(matched).isEmpty()) throw new TableException("Not every column that's needed is matched");
        return matched;
    }

    /** For the next file with the same names of columns. */
    public void remember(UUID userId, MatchedFile file) {
        savedMatches.save(userId, file);
    }

    private static PreviewRowResponseDTO toRow(ParsedTransaction each, InvestmentAccount account) {
        return new PreviewRowResponseDTO(each.getRowNumber(), each.getTransactionType().name(), each.getTransactionDate().toString(),
                each.getInstrumentName() != null ? each.getInstrumentName() : each.getIsin(), text(each.getQuantity()), text(each.getPrice()),
                each.getPriceCurrency(), text(each.getAmount()), each.getCurrency() != null ? each.getCurrency() : account.getCurrency(),
                text(each.getFee()));
    }

    private static String text(BigDecimal value) {
        return value == null ? null : value.toPlainString();
    }
}
