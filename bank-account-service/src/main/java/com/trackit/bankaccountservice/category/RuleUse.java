package com.trackit.bankaccountservice.category;

import com.trackit.bankaccountservice.model.CategorizationStatus;
import com.trackit.bankaccountservice.model.Category;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionRule;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

//What rules do to the user's transactions, for the page where they're managed. The first rule that fits wins, as in
//Categoriser. Changes nothing.
public final class RuleUse {

    private RuleUse() {
    }

    //How many transactions each rule decides, also the ones where the user then chose for themselves. In priority order.
    public static Map<TransactionRule, Integer> count(List<TransactionRule> rules, List<Transaction> transactions) {
        Map<TransactionRule, Integer> counts = new IdentityHashMap<>();
        for (Transaction transaction : transactions) {
            for (TransactionRule rule : rules) {
                if (Categoriser.matches(rule, transaction)) {
                    counts.merge(rule, 1, Integer::sum);
                    break;
                }
            }
        }
        return counts;
    }

    //What saving a rule would do. The rules before it are the ones that count more.
    public static Effect of(TransactionRule rule, List<TransactionRule> before, List<Transaction> transactions) {
        List<Transaction> fits = new ArrayList<>();
        int already = 0;
        int changes = 0;
        for (Transaction transaction : transactions) {
            if (!Categoriser.matches(rule, transaction)) continue;
            fits.add(transaction);
            if (hasCategory(transaction, rule.getCategory())) {
                already++;
            } else if (transaction.getCategorizationStatus() != CategorizationStatus.MANUAL
                    && before.stream().noneMatch(earlier -> Categoriser.matches(earlier, transaction))) {
                changes++;
            }
        }
        fits.sort(Comparator.comparing(Transaction::getBookingDate).reversed());
        return new Effect(fits, already, changes);
    }

    private static boolean hasCategory(Transaction transaction, Category category) {
        return transaction.getCategory() != null && transaction.getCategory().getId().equals(category.getId());
    }

    //The transactions that fit, the newest first, how many have the category already, and how many would get it
    public record Effect(List<Transaction> fits, int already, int changes) {
    }
}
