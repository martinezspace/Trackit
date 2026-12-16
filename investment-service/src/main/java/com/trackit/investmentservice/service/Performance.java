package com.trackit.investmentservice.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.function.Predicate;

import static com.trackit.investmentservice.service.AccountHistoryService.addUnlessUnknown;

//How much something earned between the end of one day and the end of another
//Null amounts are unknown
record Performance(BigDecimal value, BigDecimal change, BigDecimal putIn, BigDecimal earned, BigDecimal invested) {

    //Money put in, or taken out when negative. A null amount is unknown.
    record Flow(LocalDate date, BigDecimal amount) {}

    //income: what it paid out, such as dividends, so it isn't part of the value
    //held: whether there was anything at the end of a day
    static Performance between(LocalDate from, LocalDate to, BigDecimal valueBefore, BigDecimal value,
                               List<Flow> flows, BigDecimal income, Predicate<LocalDate> held) {
        BigDecimal putIn = BigDecimal.ZERO;
        for (Flow flow : flows) putIn = addUnlessUnknown(putIn, flow.amount());

        BigDecimal change = minus(value, valueBefore);
        BigDecimal earned = addUnlessUnknown(minus(change, putIn), income);
        BigDecimal invested = valueBefore == null || putIn == null ? null : average(from, to, valueBefore, flows, held);
        return new Performance(value, change, putIn, earned, invested);
    }

    static Performance unknown(BigDecimal value) {
        return new Performance(value, null, null, null, null);
    }

    BigDecimal changePct() {
        return percent(change, minus(value, change));
    }

    BigDecimal returnPct() {
        return percent(earned, invested);
    }

    //The money at work on an average day, counting only days on which something was held.
    //With the whole period instead, a share bought last week would show many times its real return.
    private static BigDecimal average(LocalDate from, LocalDate to, BigDecimal valueBefore, List<Flow> flows,
                                      Predicate<LocalDate> held) {
        NavigableMap<LocalDate, BigDecimal> byDate = new TreeMap<>();
        flows.forEach(flow -> byDate.merge(flow.date(), flow.amount(), BigDecimal::add));

        BigDecimal invested = valueBefore;
        BigDecimal sum = BigDecimal.ZERO;
        int days = 0;
        for (LocalDate date = from; date.isBefore(to); date = date.plusDays(1)) {
            invested = invested.add(byDate.getOrDefault(date, BigDecimal.ZERO));
            if (!held.test(date)) {
                //What was lost or gained by then isn't invested any more
                invested = BigDecimal.ZERO;
                continue;
            }
            //More was taken out than was ever put in, so none of the user's own money is left in it
            sum = sum.add(invested.max(BigDecimal.ZERO));
            days++;
        }
        return days == 0 ? BigDecimal.ZERO : sum.divide(BigDecimal.valueOf(days), 4, RoundingMode.HALF_UP);
    }

    //A share of next to nothing would be a huge number that says nothing
    private static BigDecimal percent(BigDecimal part, BigDecimal whole) {
        if (part == null || whole == null || whole.compareTo(BigDecimal.ONE) < 0) return null;
        return part.multiply(BigDecimal.valueOf(100)).divide(whole, 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal minus(BigDecimal a, BigDecimal b) {
        return a == null || b == null ? null : a.subtract(b);
    }
}
