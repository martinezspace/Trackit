package com.trackit.bankaccountservice.category;

import com.trackit.bankaccountservice.model.CategorizationStatus;
import com.trackit.bankaccountservice.model.Category;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionRule;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import com.trackit.bankaccountservice.repository.TransactionRuleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

//Turns the categories the user chose without remembering them into rules, so that they aren't lost with the
//transactions when an account is deleted, and so that new transactions like them are sorted the same way.
//Transactions are taken together as a remembered choice would cover them (RuleBook.Cover).
//Nothing is learned where the user's choices differ, where a rule already decides, where the user deleted the rule
//before, or where the starter guesses already give the same category.
@Component
@RequiredArgsConstructor
public class RuleLearner {

    //Of the user's choices for the same payee, this many must be the same category. Above this, a choice that
    //differs is an exception, such as a present bought where groceries usually are.
    static final double AGREEING = 0.8;

    private final TransactionRepository transactionRepository;
    private final TransactionRuleRepository ruleRepository;
    private final RuleBook ruleBook;

    //Returns how many rules it added. Categorising again is up to the caller.
    @Transactional
    public int learn(UUID userId) {
        List<TransactionRule> active = ruleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId);
        List<TransactionRule> everRuled = ruleRepository.findByUserId(userId);
        //After every rule the user has, so that those still win
        int priority = active.stream().mapToInt(TransactionRule::getPriority).min().orElse(1) - 1;

        Map<RuleBook.Cover, List<Transaction>> chosen = transactionRepository.findByUserId(userId).stream()
                .filter(transaction -> transaction.getCategorizationStatus() == CategorizationStatus.MANUAL)
                .filter(transaction -> transaction.getCategory() != null)
                .filter(transaction -> RuleBook.coverOf(transaction) != null)
                .collect(Collectors.groupingBy(transaction -> sameCase(RuleBook.coverOf(transaction))));

        int added = 0;
        for (Map.Entry<RuleBook.Cover, List<Transaction>> entry : chosen.entrySet()) {
            List<Transaction> transactions = entry.getValue();
            if (everRuled.stream().anyMatch(entry.getKey()::isOf)) continue;
            if (transactions.stream().anyMatch(transaction -> active.stream()
                    .anyMatch(rule -> Categoriser.matches(rule, transaction)))) continue;
            Category category = mostChosen(transactions);
            if (category == null || guessedAlready(transactions, category)) continue;
            ruleBook.learn(userId, transactions.getFirst(), category, priority--);
            added++;
        }
        return added;
    }

    //The category of most of them, when enough agree
    private static Category mostChosen(List<Transaction> transactions) {
        Map<UUID, Long> counts = transactions.stream()
                .collect(Collectors.groupingBy(transaction -> transaction.getCategory().getId(), Collectors.counting()));
        Map.Entry<UUID, Long> most = counts.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow();
        if (most.getValue() < AGREEING * transactions.size()) return null;
        Map<UUID, Category> categories = transactions.stream().map(Transaction::getCategory)
                .collect(Collectors.toMap(Category::getId, Function.identity(), (a, b) -> a));
        return categories.get(most.getKey());
    }

    private static boolean guessedAlready(List<Transaction> transactions, Category category) {
        return category.getCode() != null && transactions.stream().allMatch(transaction ->
                StarterRules.guess(transaction.getDirection(), transaction.getMerchantName(), transaction.getDescription())
                        .map(Enum::name).filter(category.getCode()::equals).isPresent());
    }

    //"Sklep Merkus" and "SKLEP MERKUS" are the same payee
    private static RuleBook.Cover sameCase(RuleBook.Cover cover) {
        return new RuleBook.Cover(cover.field(), Objects.requireNonNull(Payees.key(cover.pattern())), cover.direction());
    }
}
