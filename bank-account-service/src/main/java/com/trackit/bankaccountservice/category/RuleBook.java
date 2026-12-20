package com.trackit.bankaccountservice.category;

import com.trackit.bankaccountservice.model.Category;
import com.trackit.bankaccountservice.model.RuleMatchField;
import com.trackit.bankaccountservice.model.TransactionRule;
import com.trackit.bankaccountservice.repository.TransactionRuleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

//Rules the user adds by choosing a category, rather than by writing one. A newer one goes before the older ones.
@Component
@RequiredArgsConstructor
public class RuleBook {

    private final TransactionRuleRepository ruleRepository;

    //Every transaction with this other account from now on
    public void rememberAccount(UUID userId, String number, String name, Category category) {
        save(userId, RuleMatchField.ACCOUNT, Categoriser.compact(number), name, category);
    }

    //Every transaction with this shop or person from now on
    public void rememberMerchant(UUID userId, String merchant, Category category) {
        save(userId, RuleMatchField.MERCHANT, merchant, merchant, category);
    }

    private void save(UUID userId, RuleMatchField field, String pattern, String name, Category category) {
        List<TransactionRule> rules = ruleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId);
        TransactionRule rule = rules.stream()
                .filter(existing -> existing.getMatchField() == field && existing.getMatchPattern().equalsIgnoreCase(pattern))
                .findFirst().orElseGet(TransactionRule::new);
        rule.setUserId(userId);
        rule.setName(cut(name, 100));
        rule.setMatchField(field);
        rule.setMatchPattern(cut(pattern, 255));
        rule.setCategory(category);
        rule.setPriority(rules.isEmpty() ? 1 : rules.getFirst().getPriority() + 1);
        rule.setActive(true);
        ruleRepository.save(rule);
    }

    private static String cut(String text, int length) {
        return text.length() > length ? text.substring(0, length) : text;
    }
}
