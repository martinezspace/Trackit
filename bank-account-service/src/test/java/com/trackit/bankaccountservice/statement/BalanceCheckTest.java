package com.trackit.bankaccountservice.statement;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BalanceCheckTest {

    @Test
    void mismatched_findsNothing_whenEachRowStartsWhereAnotherEnded_evenOutOfOrderWithinADay() {
        //Within a day the bank lists 200 before -50, but posted them the other way round
        List<StatementRow> rows = List.of(row(1, "1000", "1000"), row(2, "200", "1150"), row(3, "-50", "950"));

        assertThat(BalanceCheck.mismatched(rows)).contains(java.util.Set.of());
    }

    @Test
    void mismatched_findsARowThatDoesntFollow() {
        List<StatementRow> rows = List.of(row(1, "1000", "1000"), row(2, "-50", "950"), row(3, "-20", "900"),
                row(4, "-100", "800"));

        assertThat(BalanceCheck.mismatched(rows)).contains(java.util.Set.of(3));
    }

    @Test
    void mismatched_givesUp_whenTheBalanceColumnIsntARunningBalance() {
        List<StatementRow> rows = List.of(row(1, "-10", "5000"), row(2, "-20", "5000"), row(3, "-30", "4000"),
                row(4, "-40", "6000"));

        assertThat(BalanceCheck.mismatched(rows)).isEmpty();
    }

    @Test
    void looksLikeCard_isTrue_whenEveryRowHasTheSameBalance() {
        assertThat(BalanceCheck.looksLikeCard(List.of(row(1, "-10", "5000"), row(2, "-20", "5000"),
                row(3, "-30", "5000")))).isTrue();
    }

    @Test
    void looksLikeCard_isFalse_forARunningBalance_orTooFewRowsToTell() {
        assertThat(BalanceCheck.looksLikeCard(List.of(row(1, "1000", "1000"), row(2, "-50", "950"),
                row(3, "-20", "930")))).isFalse();
        assertThat(BalanceCheck.looksLikeCard(List.of(row(1, "-10", "5000"), row(2, "-20", "5000")))).isFalse();
    }

    private static StatementRow row(int number, String amount, String balance) {
        LocalDate day = LocalDate.of(2026, 1, 1);
        return new StatementRow(number, day, day, "Opis", null, null, new BigDecimal(amount), new BigDecimal(balance));
    }
}
