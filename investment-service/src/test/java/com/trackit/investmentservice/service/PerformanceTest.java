package com.trackit.investmentservice.service;

import com.trackit.investmentservice.service.Performance.Flow;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class PerformanceTest {

    private static final LocalDate START = LocalDate.of(2025, 12, 31);
    private static final LocalDate END = START.plusDays(10);

    @Test
    void between_separatesDepositsFromEarnings() {
        Values values = new Values("1000").on(1, "1650");
        Performance result = between(values, List.of(flow(1, "500")), List.of(), List.of());

        assertThat(result.putIn()).isEqualByComparingTo("500");
        assertThat(result.earned()).isEqualByComparingTo("150");
        //Money put in during a day already counts for that day: 150 on 1500
        assertThat(result.returnPct()).isEqualByComparingTo("10");
    }

    @Test
    void between_isTheSame_whateverWasPutIn() {
        //Up 10% and then down 10%, with a lot more money in for the fall
        Values small = new Values("1000").on(3, "1100").on(6, "990");
        Values big = new Values("1000").on(3, "1100").on(4, "11100").on(6, "9990");

        Performance withoutMore = between(small, List.of(), List.of(), List.of());
        Performance withMore = between(big, List.of(flow(4, "10000")), List.of(), List.of());

        assertThat(withoutMore.returnPct()).isEqualByComparingTo("-1");
        assertThat(withMore.returnPct()).isEqualByComparingTo("-1");
        //In money the fall cost more than the rise brought
        assertThat(withMore.earned()).isEqualByComparingTo("-1010");
    }

    @Test
    void between_sharesWhatWasEarned_outOfWhatWasInAndPutIn() {
        Values small = new Values("1000").on(3, "1100").on(6, "990");
        Values big = new Values("1000").on(3, "1100").on(4, "11100").on(6, "9990");

        //Without money put in, it's the same as the time-weighted one
        assertThat(between(small, List.of(), List.of(), List.of()).putInReturnPct()).isEqualByComparingTo("-1");
        //1010 lost out of the 1000 there was and the 10000 put in
        Performance withMore = between(big, List.of(flow(4, "10000")), List.of(), List.of());
        assertThat(withMore.earned()).isEqualByComparingTo("-1010");
        assertThat(withMore.putInReturnPct()).isEqualByComparingTo("-9.18");
    }

    @Test
    void between_givesTwoThingsTogether_aReturnBetweenTheirs() {
        //One put in late and earned 50%, the other was in all along and lost 10%
        Values late = new Values("0").on(8, "1500");
        Values early = new Values("1000").on(8, "900");
        Values both = new Values("1000").on(8, "2400");

        assertThat(between(late, List.of(flow(7, "1000")), List.of(), List.of()).putInReturnPct()).isEqualByComparingTo("50");
        assertThat(between(early, List.of(), List.of(), List.of()).putInReturnPct()).isEqualByComparingTo("-10");
        assertThat(between(both, List.of(flow(7, "1000")), List.of(), List.of()).putInReturnPct()).isEqualByComparingTo("20");
    }

    @Test
    void between_countsMoneyMovedBetweenAccountsOnce_whenTheyAreAddedUp() {
        //Taken out of one and put in the other on the same day
        Values values = new Values("1000").on(5, "1000").on(9, "1100");
        List<Flow> moved = List.of(flow(5, "-1000"), flow(5, "1000"));

        assertThat(between(values, moved, List.of(), List.of()).putInReturnPct()).isEqualByComparingTo("10");
    }

    @Test
    void between_hasNoReturnOnMoneyPutIn_whenNothingWasEverIn() {
        Values values = new Values("0");

        assertThat(between(values, List.of(), List.of(), List.of()).putInReturnPct()).isNull();
    }

    @Test
    void between_countsMoneyPutInAgain_asMoreMoneyPutToWork() {
        //1000 was put in, sold for 1100 and taken out, and the same 1000 was put in again and ended at 1050
        Values values = new Values("0").on(5, "1000").on(8, "1100").on(9, "0").on(20, "1000").on(30, "1050");
        Performance result = Performance.between(START, START.plusDays(30), values::on,
                List.of(flow(5, "1000"), flow(9, "-1100"), flow(20, "1000")), List.of(), List.of(), BigDecimal.ZERO);

        assertThat(result.earned()).isEqualByComparingTo("150");
        //+10% and then +5%
        assertThat(result.returnPct()).isEqualByComparingTo("15.5");
        //Only the 16 days with money in count for a return per year: 5 to 9 and 20 to 30
        assertThat(result.investedDays()).isEqualTo(16);
        //Taking money out doesn't make what was put in smaller, so 150 out of the 2000 put in
        assertThat(result.putInReturnPct()).isEqualByComparingTo("7.5");
    }

    @Test
    void between_countsWhatWasPaidOut_onlyInTheReturnWithDividends() {
        //An instrument's dividend leaves it for the account's cash
        Values values = new Values("1000").on(2, "980").on(5, "1078");
        List<Flow> dividend = List.of(flow(2, "50"));
        Performance result = between(values, List.of(), dividend, dividend);

        assertThat(result.earned()).isEqualByComparingTo("128");
        assertThat(result.dividends()).isEqualByComparingTo("50");
        //+3% with the dividend, then +10%
        assertThat(result.returnPct()).isEqualByComparingTo("13.3");
        //-2%, then +10%
        assertThat(result.priceReturnPct()).isEqualByComparingTo("7.8");
        //128 and 78 out of the 1000 that was in
        assertThat(result.putInReturnPct()).isEqualByComparingTo("12.8");
        assertThat(result.pricePutInReturnPct()).isEqualByComparingTo("7.8");
    }

    @Test
    void between_takesDividendsOut_whenTheyStayInTheValue() {
        //An account keeps its dividends as cash
        Values values = new Values("1000").on(2, "1050");
        Performance result = between(values, List.of(), List.of(), List.of(flow(2, "50")));

        assertThat(result.returnPct()).isEqualByComparingTo("5");
        assertThat(result.priceReturnPct()).isEqualByComparingTo("0");
        assertThat(result.putInReturnPct()).isEqualByComparingTo("5");
        assertThat(result.pricePutInReturnPct()).isEqualByComparingTo("0");
    }

    @Test
    void between_isZero_whileNothingIsIn() {
        Values values = new Values("0").on(9, "990");
        Performance boughtLate = between(values, List.of(flow(9, "1000")), List.of(), List.of());

        assertThat(boughtLate.earned()).isEqualByComparingTo("-10");
        assertThat(boughtLate.returnPct()).isEqualByComparingTo("-1");
    }

    @Test
    void between_leavesItUnknown_whenAnythingIsUnknown() {
        Values missingDay = new Values("1000").on(4, null).on(5, "1000");

        assertThat(between(new Values(null), List.of(), List.of(), List.of()).earned()).isNull();
        assertThat(between(missingDay, List.of(), List.of(), List.of()).returnPct()).isNull();
        assertThat(between(new Values("1000"), List.of(new Flow(END, null)), List.of(), List.of()).returnPct()).isNull();
        assertThat(between(new Values("1000"), List.of(), List.of(), List.of(new Flow(END, null))).returnPct()).isNull();
    }

    private static Performance between(Values values, List<Flow> flows, List<Flow> paidOut, List<Flow> dividends) {
        return Performance.between(START, END, values::on, flows, paidOut, dividends, BigDecimal.ZERO);
    }

    private static Flow flow(int day, String amount) {
        return new Flow(START.plusDays(day), new BigDecimal(amount));
    }

    //What something was worth at the end of each day. A value lasts until the next one.
    private static final class Values {
        private final Map<Integer, String> changes = new HashMap<>();

        Values(String atStart) {
            changes.put(0, atStart);
        }

        Values on(int day, String value) {
            changes.put(day, value);
            return this;
        }

        BigDecimal on(LocalDate date) {
            for (int day = (int) (date.toEpochDay() - START.toEpochDay()); day >= 0; day--) {
                if (changes.containsKey(day)) {
                    String value = changes.get(day);
                    return value == null ? null : new BigDecimal(value);
                }
            }
            return BigDecimal.ZERO;
        }
    }
}
