package com.trackit.bankaccountservice.category;

import com.trackit.bankaccountservice.model.Category;
import com.trackit.bankaccountservice.model.RuleMatchField;
import com.trackit.bankaccountservice.model.TransactionRule;
import com.trackit.bankaccountservice.repository.TransactionRuleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RuleBookTest {

    @Mock private TransactionRuleRepository ruleRepository;
    @InjectMocks private RuleBook ruleBook;

    private final UUID userId = UUID.randomUUID();
    private final Category category = new Category();

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void rememberMerchant_goesBeforeTheUsersOtherRules() {
        TransactionRule older = rule(RuleMatchField.MERCHANT, "Kawiarnia", 7);
        when(ruleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId)).thenReturn(List.of(older));

        ruleBook.rememberMerchant(userId, "Lidl Polska", category);

        TransactionRule saved = saved();
        assertThat(saved.getMatchField()).isEqualTo(RuleMatchField.MERCHANT);
        assertThat(saved.getMatchPattern()).isEqualTo("Lidl Polska");
        assertThat(saved.getPriority()).isEqualTo(8);
        assertThat(saved.getCategory()).isSameAs(category);
    }

    @Test
    void rememberAccount_keepsTheNumberWithoutSpaces_andChangesTheRuleItAlreadyHas() {
        TransactionRule existing = rule(RuleMatchField.ACCOUNT, "99109000000000000000000001", 3);
        when(ruleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId)).thenReturn(List.of(existing));

        ruleBook.rememberAccount(userId, "PL 99 1090 0000 0000 0000 0000 0001", "Savings", category);

        TransactionRule saved = saved();
        assertThat(saved).isSameAs(existing);
        assertThat(saved.getMatchPattern()).isEqualTo("99109000000000000000000001");
        assertThat(saved.getName()).isEqualTo("Savings");
        assertThat(saved.getCategory()).isSameAs(category);
    }

    private TransactionRule saved() {
        ArgumentCaptor<TransactionRule> rule = ArgumentCaptor.forClass(TransactionRule.class);
        verify(ruleRepository).save(rule.capture());
        return rule.getValue();
    }

    private static TransactionRule rule(RuleMatchField field, String pattern, int priority) {
        TransactionRule rule = new TransactionRule();
        rule.setMatchField(field);
        rule.setMatchPattern(pattern);
        rule.setPriority(priority);
        return rule;
    }
}
