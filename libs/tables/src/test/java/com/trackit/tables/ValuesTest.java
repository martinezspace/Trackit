package com.trackit.tables;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ValuesTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "31.01.2026          | DAY_FIRST   | 2026-01-31T00:00",
            "3/4/2026            | DAY_FIRST   | 2026-04-03T00:00",
            "3/4/2026            | MONTH_FIRST | 2026-03-04T00:00",
            "03-04-26 9:05       | DAY_FIRST   | 2026-04-03T09:05",
            "26/04/03            | YEAR_FIRST  | 2026-04-03T00:00",
            "2026-01-31T10:20:30.123Z | DAY_FIRST | 2026-01-31T10:20:30",
            "20260131            | DAY_FIRST   | 2026-01-31T00:00",
            "31 Jan 2026         | MONTH_FIRST | 2026-01-31T00:00",
            "Jan 31, 2026 1:05 PM | DAY_FIRST  | 2026-01-31T13:05",
            "31 października 2026 | DAY_FIRST  | 2026-10-31T00:00",
            "1 wrz 2026          | DAY_FIRST   | 2026-09-01T00:00"})
    void dateTime_readsTheWaysADayIsWritten(String text, DateOrder order, String expected) {
        assertThat(Values.dateTime(Cell.of(text), order)).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"31.13.2026", "1.234", "1.234.567", "Razem", "12", "30.02.2026", "2026"})
    void dateTime_fails_whenItIsNoDay(String text) {
        assertThatThrownBy(() -> Values.dateTime(Cell.of(text), DateOrder.DAY_FIRST)).isInstanceOf(UnreadableValueException.class);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "1 234,56      | COMMA | 1234.56",
            "1.234,56      | COMMA | 1234.56",
            "1,234.56      | POINT | 1234.56",
            "1,234         | POINT | 1234",
            "1,234         | COMMA | 1.234",
            "-12,50 zł     | COMMA | -12.50",
            "PLN 12.50     | POINT | 12.50",
            "$-12.50       | POINT | -12.50",
            "-$12.50       | POINT | -12.50",
            "(12.50)       | POINT | -12.50",
            "12.50-        | POINT | -12.50",
            "−5            | POINT | -5",
            "+5            | COMMA | 5",
            "1'234.50      | POINT | 1234.50",
            ".5            | POINT | .5"})
    void number_readsTheWaysAnAmountIsWritten(String text, DecimalMark mark, String expected) {
        assertThat(Values.number(Cell.of(text), mark)).isEqualByComparingTo(expected);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"12,50 | POINT", "12.50 | COMMA", "1.2.3 | POINT", "abc | POINT", "12.03.2026 | COMMA", "- | POINT"})
    void number_fails_ratherThanGuessing(String text, DecimalMark mark) {
        assertThatThrownBy(() -> Values.number(Cell.of(text), mark)).isInstanceOf(UnreadableValueException.class);
    }

    @Test
    void number_andDateTime_areNull_whenTheCellIsEmpty() {
        assertThat(Values.number(Cell.of(" "), DecimalMark.POINT)).isNull();
        assertThat(Values.dateTime(Cell.of("\u00a0"), DateOrder.DAY_FIRST)).isNull();
    }

    @Test
    void number_isWhatExcelSays_whateverTheMark() {
        assertThat(Values.number(new Cell("1.5", new BigDecimal("1.5"), null), DecimalMark.COMMA)).isEqualByComparingTo("1.5");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"PLN | PLN", "usd | USD", "12,50 zł | PLN", "€5 | EUR", "12.50 GBP | GBP", "GBp | GBX", "12.50 | ", "Kupno | "})
    void currency_isReadFromACodeOrASign(String text, String expected) {
        assertThat(Values.currency(Cell.of(text))).isEqualTo(expected);
    }

    @Test
    void time_readsAColumnOfItsOwn() {
        assertThat(Values.time(Cell.of("09:30"))).isEqualTo(LocalTime.of(9, 30));
        assertThat(Values.hasTime(Cell.of("2026-01-31"))).isFalse();
    }
}
