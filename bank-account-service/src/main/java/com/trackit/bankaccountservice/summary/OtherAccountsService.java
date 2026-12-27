package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.category.Banks;
import com.trackit.bankaccountservice.category.Categoriser;
import com.trackit.bankaccountservice.category.RuleBook;
import com.trackit.bankaccountservice.category.SystemCategory;
import com.trackit.bankaccountservice.dto.OtherAccountResponseDTO;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.OtherAccount;
import com.trackit.bankaccountservice.model.OtherAccountAnswer;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.CategoryRepository;
import com.trackit.bankaccountservice.repository.OtherAccountRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import com.trackit.bankaccountservice.repository.TransactionRuleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Accounts the user's money goes to that TrackIt doesn't have, and what the user says about them. */
@Service
@RequiredArgsConstructor
public class OtherAccountsService {

    public static final String UNKNOWN_NUMBER = "None of your transactions has this account number";

    private final TransactionRepository transactionRepository;
    private final BankAccountRepository accountRepository;
    private final OtherAccountRepository otherAccountRepository;
    private final TransactionRuleRepository ruleRepository;
    private final CategoryRepository categoryRepository;
    private final RuleBook ruleBook;
    private final Categoriser categoriser;
    private final Clock clock;

    /** The ones worth asking about, the largest sums first. */
    @Transactional(readOnly = true)
    public List<OtherAccountResponseDTO> find(UUID userId) {
        List<Transaction> transactions = transactionRepository.findByUserId(userId);
        List<BankAccount> accounts = accountRepository.findByUserId(userId);

        Set<String> settled = new HashSet<>();
        accounts.stream().map(BankAccount::getIban).filter(Objects::nonNull).map(Categoriser::compact).forEach(settled::add);
        otherAccountRepository.findByUserId(userId).forEach(answered -> settled.add(answered.getNumber()));
        //Accounts the user had here and deleted, which is an answer too
        ruleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId).stream()
                .filter(RuleBook::saysItsMine).forEach(rule -> settled.add(Categoriser.compact(rule.getMatchPattern())));

        Set<String> deposits = Deposits.find(transactions, accounts).stream().map(Deposits.Deposit::number)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        return OtherAccounts.find(transactions, settled, deposits).stream().map(OtherAccountsService::toDTO).toList();
    }

    /**
     * The user's own: what goes there is a transfer from now on, and so is what already went. Money that counts as
     * investing stays so. Someone else's: it's never taken for the user's again.
     */
    @Transactional
    public void answer(UUID userId, String number, OtherAccountAnswer answer) {
        String compact = Categoriser.compact(number);
        List<Transaction> transactions = transactionRepository.findByUserId(userId).stream()
                .filter(transaction -> compact.equals(OtherAccounts.numberOf(transaction))).toList();
        if (transactions.isEmpty()) throw new IllegalArgumentException(UNKNOWN_NUMBER);

        OtherAccount saved = otherAccountRepository.findByUserIdAndNumber(userId, compact).orElseGet(OtherAccount::new);
        saved.setUserId(userId);
        saved.setNumber(compact);
        saved.setAnswer(answer);
        saved.setAnsweredAt(clock.instant());
        otherAccountRepository.save(saved);

        if (answer == OtherAccountAnswer.NOT_MINE) {
            ruleBook.forgetItsMine(userId, compact);
        } else if (OtherAccounts.kindOf(transactions) != OtherAccounts.Kind.INVESTING) {
            categoryRepository.findByCode(SystemCategory.OWN_TRANSFER.name()).ifPresent(transfer ->
                    ruleBook.rememberAccount(userId, compact, Objects.requireNonNullElse(nameOf(transactions), compact), transfer));
        }
        categoriser.categorise(userId);
    }

    private static OtherAccountResponseDTO toDTO(OtherAccounts.Found found) {
        List<Transaction> all = found.transactions();
        return new OtherAccountResponseDTO(found.number(), found.kind().name(), nameOf(all), all.getLast().getDescription(),
                Banks.of(found.number()),
                all.size(), all.getFirst().getBookingDate().toString(), all.getLast().getBookingDate().toString(),
                found.byCurrency().entrySet().stream().map(each -> new OtherAccountResponseDTO.MovedResponseDTO(each.getKey(),
                        sum(each.getValue(), TransactionDirection.OUTBOUND), sum(each.getValue(), TransactionDirection.INBOUND))).toList());
    }

    private static String sum(Collection<Transaction> transactions, TransactionDirection direction) {
        return transactions.stream().filter(each -> each.getDirection() == direction).map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String nameOf(List<Transaction> transactions) {
        Map<String, Long> names = transactions.stream().map(Transaction::getPayee).filter(Objects::nonNull)
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        return names.entrySet().stream().max(Map.Entry.<String, Long>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey).orElse(null);
    }
}
