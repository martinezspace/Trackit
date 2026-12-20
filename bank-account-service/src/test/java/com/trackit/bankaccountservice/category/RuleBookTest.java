package com.trackit.bankaccountservice.category;

import com.trackit.bankaccountservice.model.Category;
import com.trackit.bankaccountservice.model.RuleMatchField;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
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
    void remember_savesThePayee_forMoneyGoingTheSameWay_beforeTheUsersOtherRules() {
        TransactionRule older = rule(RuleMatchField.MERCHANT, "Kawiarnia", 7);
        when(ruleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId)).thenReturn(List.of(older));

        boolean remembered = ruleBook.remember(userId,
                transaction(null, "DOP. VISA 411111******1111 PŁATNOŚĆ KARTĄ 9.99 PLN SKLEP MERKUS Gdynia", null), category);

        TransactionRule saved = saved();
        assertThat(remembered).isTrue();
        assertThat(saved.getMatchField()).isEqualTo(RuleMatchField.PAYEE);
        assertThat(saved.getMatchPattern()).isEqualTo("SKLEP MERKUS");
        assertThat(saved.getDirection()).isEqualTo(TransactionDirection.OUTBOUND);
        assertThat(saved.getPriority()).isEqualTo(8);
        assertThat(saved.getCategory()).isSameAs(category);
    }

    @Test
    void remember_savesTheOtherAccount_whenTheTransactionNamesOne() {
        when(ruleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId)).thenReturn(List.of());

        ruleBook.remember(userId, transaction("Jan Testowy", "Za obiad", "'99 1090 0000 0000 0000 0000 0001"), category);

        TransactionRule saved = saved();
        assertThat(saved.getMatchField()).isEqualTo(RuleMatchField.ACCOUNT);
        assertThat(saved.getMatchPattern()).isEqualTo("99109000000000000000000001");
        assertThat(saved.getName()).isEqualTo("Jan Testowy");
        assertThat(saved.getPriority()).isEqualTo(1);
    }

    @Test
    void remember_addsAnotherRule_whenTheOneItHasIsForTheOtherWay() {
        TransactionRule inbound = rule(RuleMatchField.PAYEE, "Tata", 3);
        inbound.setDirection(TransactionDirection.INBOUND);
        when(ruleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId)).thenReturn(List.of(inbound));

        ruleBook.remember(userId, transaction("TATA", null, null), category);

        TransactionRule saved = saved();
        assertThat(saved).isNotSameAs(inbound);
        assertThat(saved.getDirection()).isEqualTo(TransactionDirection.OUTBOUND);
    }

    @Test
    void remember_savesNothing_whenThereIsNothingToGoBy() {
        assertThat(ruleBook.remember(userId, transaction(null, null, null), category)).isFalse();
        verify(ruleRepository, never()).save(any());
    }

    @Test
    void rememberAccount_keepsTheNumberWithoutSpaces_forEitherWay_andChangesTheRuleItAlreadyHas() {
        TransactionRule existing = rule(RuleMatchField.ACCOUNT, "99109000000000000000000001", 3);
        when(ruleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId)).thenReturn(List.of(existing));

        ruleBook.rememberAccount(userId, "PL 99 1090 0000 0000 0000 0000 0001", "Savings", category);

        TransactionRule saved = saved();
        assertThat(saved).isSameAs(existing);
        assertThat(saved.getMatchPattern()).isEqualTo("99109000000000000000000001");
        assertThat(saved.getName()).isEqualTo("Savings");
        assertThat(saved.getDirection()).isNull();
        assertThat(saved.getCategory()).isSameAs(category);
    }

    @Test
    void learn_savesTheRuleAtThePriorityItIsGiven() {
        when(ruleRepository.findByUserIdAndActiveTrueOrderByPriorityDesc(userId))
                .thenReturn(List.of(rule(RuleMatchField.MERCHANT, "Kawiarnia", 7)));

        ruleBook.learn(userId, transaction("Fryzjer Monika", null, null), category, -2);

        assertThat(saved().getPriority()).isEqualTo(-2);
    }

    private static Transaction transaction(String merchant, String description, String counterparty) {
        Transaction transaction = new Transaction();
        transaction.setDirection(TransactionDirection.OUTBOUND);
        transaction.setMerchantName(merchant);
        transaction.setDescription(description);
        transaction.setCounterpartyAccount(counterparty);
        return transaction;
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
