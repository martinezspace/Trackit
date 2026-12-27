package com.trackit.bankaccountservice.category;

import com.trackit.bankaccountservice.model.Category;
import com.trackit.bankaccountservice.model.RuleMatchField;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.model.TransactionRule;
import com.trackit.bankaccountservice.repository.TransactionRuleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

//Rules the user adds by choosing a category, rather than by writing one.
//A remembered choice covers every transaction with the same other account when there is one, because a name can be
//anyone's, else with the same payee, and only money going the same way. Sorting groups transactions the same way.
@Component
@RequiredArgsConstructor
public class RuleBook {

    private final TransactionRuleRepository ruleRepository;

    //What a remembered choice for it would cover. Null when there's nothing to go by.
    public static Cover coverOf(Transaction transaction) {
        String number = transaction.getCounterpartyAccount();
        if (number != null && !Categoriser.compact(number).isBlank()) {
            return new Cover(RuleMatchField.ACCOUNT, Categoriser.compact(number), transaction.getDirection());
        }
        //Worked out afresh, as the merchant may have just been changed and the stored one is updated when saved
        String payee = Payees.of(transaction.getMerchantName(), transaction.getDescription());
        return payee == null ? null : new Cover(RuleMatchField.PAYEE, payee, transaction.getDirection());
    }

    //Every transaction like this one from now on, before the user's other rules, so that the latest choice counts.
    //Says whether it could.
    public boolean remember(UUID userId, Transaction transaction, Category category) {
        Cover cover = coverOf(transaction);
        if (cover == null) return false;
        List<TransactionRule> rules = ruleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId);
        save(userId, cover, nameOf(transaction, cover), category,
                rules.isEmpty() ? 1 : rules.getFirst().getPriority() + 1, rules);
        return true;
    }

    //Every transaction with this other account from now on, either way. Before the user's other rules.
    public void rememberAccount(UUID userId, String number, String name, Category category) {
        List<TransactionRule> rules = ruleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId);
        save(userId, new Cover(RuleMatchField.ACCOUNT, Categoriser.compact(number), null), name, category,
                rules.isEmpty() ? 1 : rules.getFirst().getPriority() + 1, rules);
    }

    //Made by rememberAccount: everything with this number is a transfer between the user's own accounts
    public static boolean saysItsMine(TransactionRule rule) {
        return rule.getMatchField() == RuleMatchField.ACCOUNT && rule.getDirection() == null
                && SystemCategory.OWN_TRANSFER.name().equals(rule.getCategory().getCode());
    }

    //Rules that make money sent to this number or received from it an own transfer. Switched off, as deleted ones are.
    public void forgetItsMine(UUID userId, String number) {
        ruleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId).stream()
                .filter(rule -> rule.getMatchField() == RuleMatchField.ACCOUNT
                        && SystemCategory.OWN_TRANSFER.name().equals(rule.getCategory().getCode())
                        && Categoriser.compact(rule.getMatchPattern()).equals(Categoriser.compact(number)))
                .forEach(rule -> rule.setActive(false));
    }

    //A choice learned from transactions rather than made as a rule, so it goes after the user's other rules
    void learn(UUID userId, Transaction example, Category category, int priority) {
        Cover cover = coverOf(example);
        if (cover == null) return;
        save(userId, cover, nameOf(example, cover), category, priority,
                ruleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId));
    }

    private void save(UUID userId, Cover cover, String name, Category category, int priority,
                      List<TransactionRule> rules) {
        TransactionRule rule = rules.stream().filter(cover::isOf).findFirst().orElseGet(TransactionRule::new);
        rule.setUserId(userId);
        rule.setName(cut(name, 100));
        rule.setMatchField(cover.field());
        rule.setMatchPattern(cut(cover.pattern(), 255));
        rule.setDirection(cover.direction());
        rule.setCategory(category);
        rule.setPriority(priority);
        rule.setActive(true);
        ruleRepository.save(rule);
    }

    private static String nameOf(Transaction transaction, Cover cover) {
        String payee = Payees.of(transaction.getMerchantName(), transaction.getDescription());
        return payee != null ? payee : cover.pattern();
    }

    private static String cut(String text, int length) {
        return text.length() > length ? text.substring(0, length) : text;
    }

    //What a rule matches. Two covers are the same whatever the letter case of the payee.
    public record Cover(RuleMatchField field, String pattern, TransactionDirection direction) {

        public String key() {
            return field + " " + direction + " " + Payees.key(pattern);
        }

        boolean isOf(TransactionRule rule) {
            return rule.getMatchField() == field && rule.getDirection() == direction
                    && rule.getMatchPattern().equalsIgnoreCase(pattern);
        }
    }
}
