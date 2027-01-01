package com.trackit.bankaccountservice.category;

import com.trackit.bankaccountservice.model.CategorizationStatus;
import com.trackit.bankaccountservice.model.Category;
import com.trackit.bankaccountservice.model.RuleMatchField;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.model.TransactionRule;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

public class RuleUseTest {

    private final Category groceries = category();
    private final Category travel = category();

    @Test
    public void count_givesEachTransactionToTheFirstRuleThatFits() {
        TransactionRule first = rule("lidl", groceries);
        TransactionRule second = rule("li", travel);
        TransactionRule unused = rule("lidl", travel);

        var counts = RuleUse.count(List.of(first, second, unused),
                List.of(paid("Lidl", 1), paid("Lidl", 2), paid("Olimp", 3), paid("Orlen", 4)));

        assertThat(counts.get(first)).isEqualTo(2);
        assertThat(counts.get(second)).isEqualTo(1);
        assertThat(counts).doesNotContainKey(unused);
    }

    @Test
    public void of_saysWhatHasTheCategoryAlreadyAndWhatWouldGetIt() {
        Transaction already = paid("Lidl", 1);
        already.setCategory(groceries);
        Transaction chosenByHand = paid("Lidl", 2);
        chosenByHand.setCategory(travel);
        chosenByHand.setCategorizationStatus(CategorizationStatus.MANUAL);
        Transaction none = paid("Lidl", 3);
        Transaction guessed = paid("Lidl", 4);
        guessed.setCategory(travel);

        var effect = RuleUse.of(rule("lidl", groceries), List.of(),
                List.of(already, chosenByHand, none, guessed, paid("Orlen", 5)));

        assertThat(effect.fits()).containsExactly(guessed, none, chosenByHand, already);
        assertThat(effect.already()).isEqualTo(1);
        assertThat(effect.changes()).isEqualTo(2);
    }

    @Test
    public void of_changesNothing_whereAnEarlierRuleFits() {
        var effect = RuleUse.of(rule("lidl", groceries), List.of(rule("li", travel)), List.of(paid("Lidl", 1)));

        assertThat(effect.fits()).hasSize(1);
        assertThat(effect.changes()).isZero();
    }

    @Test
    public void of_goesByTheDirection() {
        TransactionRule rule = rule("lidl", groceries);
        rule.setDirection(TransactionDirection.INBOUND);

        assertThat(RuleUse.of(rule, List.of(), List.of(paid("Lidl", 1))).fits()).isEmpty();
    }

    private static Category category() {
        Category category = new Category();
        category.setId(UUID.randomUUID());
        return category;
    }

    private static TransactionRule rule(String pattern, Category category) {
        TransactionRule rule = new TransactionRule();
        rule.setMatchField(RuleMatchField.BOTH);
        rule.setMatchPattern(pattern);
        rule.setCategory(category);
        return rule;
    }

    private static Transaction paid(String merchant, int day) {
        Transaction transaction = new Transaction();
        transaction.setMerchantName(merchant);
        transaction.setAmount(BigDecimal.TEN);
        transaction.setDirection(TransactionDirection.OUTBOUND);
        transaction.setBookingDate(LocalDate.of(2026, 12, day));
        return transaction;
    }
}
