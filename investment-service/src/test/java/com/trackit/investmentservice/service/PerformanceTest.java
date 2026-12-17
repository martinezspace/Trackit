package com.trackit.investmentservice.service;

import com.trackit.investmentservice.service.Performance.Flow;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PerformanceTest {

    private static final LocalDate START = LocalDate.of(2025, 12, 31);
    private static final LocalDate END = LocalDate.of(2026, 12, 31);

    @Test
    void between_separatesDepositsFromEarnings() {
        Performance result = between("1000", "1650", List.of(flow(START.plusDays(1), "500")), "0");

        assertThat(result.change()).isEqualByComparingTo("650");
        assertThat(result.changePct()).isEqualByComparingTo("65");
        assertThat(result.putIn()).isEqualByComparingTo("500");
        assertThat(result.earned()).isEqualByComparingTo("150");
        //150 on 1500
        assertThat(result.returnPct()).isEqualByComparingTo("10");
    }

    @Test
    void between_comparesWithWhatWasPaid_howeverLongItWasHeld() {
        Performance boughtLate = between("0", "1050", List.of(flow(END.minusDays(7), "1000")), "0");
        Performance soldEarly = Performance.between(START, END, BigDecimal.ZERO, BigDecimal.ZERO,
                List.of(flow(START.plusDays(5), "1000"), flow(START.plusDays(12), "-900")), BigDecimal.ZERO,
                date -> !date.isBefore(START.plusDays(5)) && date.isBefore(START.plusDays(12)));

        assertThat(boughtLate.returnPct()).isEqualByComparingTo("5");
        assertThat(soldEarly.returnPct()).isEqualByComparingTo("-10");
    }

    @Test
    void between_addsIncomeToEarnings() {
        Performance result = between("1000", "980", List.of(), "50");

        assertThat(result.change()).isEqualByComparingTo("-20");
        assertThat(result.earned()).isEqualByComparingTo("30");
        assertThat(result.returnPct()).isEqualByComparingTo("3");
    }

    @Test
    void between_hasNoChangePercentage_whenThereWasNothingBefore() {
        Performance boughtToday = between("0", "990", List.of(flow(END, "1000")), "0");

        assertThat(boughtToday.earned()).isEqualByComparingTo("-10");
        assertThat(boughtToday.changePct()).isNull();
        assertThat(boughtToday.returnPct()).isEqualByComparingTo("-1");
    }

    @Test
    void between_countsReinvestedMoneyOnce() {
        //1000 was put in, sold for 1100, and the same 1000 was put in again
        Performance result = Performance.between(START, END, BigDecimal.ZERO, amount("1050"),
                List.of(flow(START.plusDays(5), "1000"), flow(START.plusDays(9), "-1100"), flow(START.plusDays(20), "1000")),
                BigDecimal.ZERO, date -> !date.isBefore(START.plusDays(5))
                        && (date.isBefore(START.plusDays(9)) || !date.isBefore(START.plusDays(20))));

        assertThat(result.earned()).isEqualByComparingTo("150");
        assertThat(result.returnPct()).isEqualByComparingTo("15");
    }

    @Test
    void between_leavesEarningsUnknown_whenAnythingIsUnknown() {
        assertThat(between(null, "1000", List.of(), "0").earned()).isNull();
        assertThat(between("1000", null, List.of(), "0").earned()).isNull();
        assertThat(between("1000", "1000", List.of(), null).earned()).isNull();
        assertThat(between("1000", "1000", List.of(new Flow(END, null)), "0").returnPct()).isNull();
    }

    //Held from the start, or since the first flow
    private static Performance between(String before, String value, List<Flow> flows, String income) {
        LocalDate first = "0".equals(before) ? flows.getFirst().date() : START;
        return Performance.between(START, END, amount(before), amount(value), flows, amount(income),
                date -> !date.isBefore(first));
    }

    private static Flow flow(LocalDate date, String amount) {
        return new Flow(date, amount(amount));
    }

    private static BigDecimal amount(String amount) {
        return amount == null ? null : new BigDecimal(amount);
    }
}
