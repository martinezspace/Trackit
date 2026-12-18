package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.PerformanceResponseDTO;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.trackit.investmentservice.service.AccountHistoryService.addUnlessUnknown;
import static com.trackit.investmentservice.service.Amounts.minus;
import static com.trackit.investmentservice.service.Amounts.money;

//How much something earned between the end of one day and the end of another. Null amounts are unknown.
//The returns are time-weighted: how much each złoty earned while it was in, so new money is never a gain
//and putting money in just before a fall or a rise doesn't change them.
//The money-weighted return does count when money went in: it's the one steady rate that would have turned
//the same payments into the same value (XIRR), for the whole period.
//investedDays: how many days of the period had money in them. Only those count for returns per year.
record Performance(BigDecimal value, BigDecimal putIn, BigDecimal earned, BigDecimal returnPct,
                   BigDecimal priceReturnPct, BigDecimal moneyWeightedPct, BigDecimal priceMoneyWeightedPct,
                   Long investedDays,
                   BigDecimal dividends, BigDecimal taxes) {

    private static final MathContext PRECISION = MathContext.DECIMAL64;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    //Money put in, or taken out when negative, or paid out such as a dividend. A null amount is unknown.
    record Flow(LocalDate date, BigDecimal amount) {}

    //valueOn: what it was worth at the end of a day
    //flows: money put in or taken out, which is never earned
    //paidOut: what it paid out that isn't part of its value any more, such as an instrument's dividends
    //dividends: what was received as dividends, after tax, for the return without them
    static Performance between(LocalDate from, LocalDate to, Function<LocalDate, BigDecimal> valueOn, List<Flow> flows,
                               List<Flow> paidOut, List<Flow> dividends, BigDecimal taxes) {
        BigDecimal valueBefore = valueOn.apply(from);
        BigDecimal value = valueOn.apply(to);
        BigDecimal putIn = total(flows);
        BigDecimal earned = addUnlessUnknown(minus(minus(value, valueBefore), putIn), total(paidOut));
        BigDecimal dividendsTotal = total(dividends);

        BigDecimal returnPct = null;
        BigDecimal priceReturnPct = null;
        BigDecimal moneyWeightedPct = null;
        BigDecimal priceMoneyWeightedPct = null;
        Long investedDays = null;
        if (earned != null && dividendsTotal != null) {
            Growth growth = chained(from, to, valueOn, byDate(flows), byDate(paidOut), byDate(dividends));
            if (growth != null) {
                returnPct = percent(growth.total());
                priceReturnPct = percent(growth.priceOnly());
            }
            Map<LocalDate, Long> clock = clock(from, to, valueOn, byDate(flows));
            investedDays = clock.get(to);
            moneyWeightedPct = moneyWeighted(from, to, clock, valueBefore, value, flows, paidOut);
            //Without dividends: as if each had been money put in, so it isn't earned
            List<Flow> withoutDividends = new ArrayList<>(paidOut);
            dividends.forEach(dividend -> withoutDividends.add(new Flow(dividend.date(), dividend.amount().negate())));
            priceMoneyWeightedPct = moneyWeighted(from, to, clock, valueBefore, value, flows, withoutDividends);
        }
        return new Performance(value, putIn, earned, returnPct, priceReturnPct, moneyWeightedPct,
                priceMoneyWeightedPct, investedDays, dividendsTotal, taxes);
    }

    static Performance unknown(BigDecimal value) {
        return new Performance(value, null, null, null, null, null, null, null, null, null);
    }

    PerformanceResponseDTO toDTO() {
        PerformanceResponseDTO response = new PerformanceResponseDTO();
        response.setValue(money(value));
        response.setPutIn(money(putIn));
        response.setEarned(money(earned));
        response.setReturnPct(Objects.toString(returnPct, null));
        response.setPriceReturnPct(Objects.toString(priceReturnPct, null));
        response.setMoneyWeightedPct(Objects.toString(moneyWeightedPct, null));
        response.setPriceMoneyWeightedPct(Objects.toString(priceMoneyWeightedPct, null));
        response.setInvestedDays(investedDays);
        response.setDividends(money(dividends));
        response.setTaxes(money(taxes));
        return response;
    }

    private record Growth(BigDecimal total, BigDecimal priceOnly) {}

    //Each day's gain as a share of what was in it that day, multiplied together.
    //Money put in during a day already counts for that day, money taken out only from the next one.
    //A day with nothing in it doesn't change anything.
    private static Growth chained(LocalDate from, LocalDate to, Function<LocalDate, BigDecimal> valueOn,
                                  Map<LocalDate, List<Flow>> flows, Map<LocalDate, List<Flow>> paidOut,
                                  Map<LocalDate, List<Flow>> dividends) {
        BigDecimal total = BigDecimal.ONE;
        BigDecimal priceOnly = BigDecimal.ONE;
        BigDecimal before = valueOn.apply(from);
        for (LocalDate date = from.plusDays(1); !date.isAfter(to); date = date.plusDays(1)) {
            BigDecimal after = valueOn.apply(date);
            if (before == null || after == null) return null;

            BigDecimal putIn = BigDecimal.ZERO;
            BigDecimal takenOut = BigDecimal.ZERO;
            for (Flow flow : flows.getOrDefault(date, List.of())) {
                if (flow.amount().signum() > 0) putIn = putIn.add(flow.amount());
                else takenOut = takenOut.add(flow.amount());
            }
            BigDecimal invested = before.add(putIn);
            if (invested.compareTo(BigDecimal.ONE) >= 0) {
                BigDecimal gain = after.subtract(before).subtract(putIn).subtract(takenOut)
                        .add(sumOf(paidOut.get(date)));
                BigDecimal priceGain = gain.subtract(sumOf(dividends.get(date)));
                total = total.multiply(BigDecimal.ONE.add(gain.divide(invested, PRECISION)), PRECISION);
                priceOnly = priceOnly.multiply(BigDecimal.ONE.add(priceGain.divide(invested, PRECISION)), PRECISION);
            }
            before = after;
        }
        return new Growth(total, priceOnly);
    }

    private record Payment(double amount, long day) {}

    //The number of days with money in, from the start of the period until the end of each day. A day counts when
    //something was in at the start of it or was put in during it, as in the time-weighted return.
    //Time with nothing in doesn't pass for the money-weighted return, so a few months with almost nothing in,
    //a year before most of the money came, don't make it far too big.
    private static Map<LocalDate, Long> clock(LocalDate from, LocalDate to, Function<LocalDate, BigDecimal> valueOn,
                                              Map<LocalDate, List<Flow>> flows) {
        Map<LocalDate, Long> clock = new HashMap<>();
        long days = 0;
        clock.put(from, days);
        BigDecimal before = valueOn.apply(from);
        for (LocalDate date = from.plusDays(1); !date.isAfter(to); date = date.plusDays(1)) {
            boolean putIn = flows.getOrDefault(date, List.of()).stream().anyMatch(flow -> flow.amount().signum() > 0);
            //An unknown value may have been something
            if (before == null || before.compareTo(BigDecimal.ONE) >= 0 || putIn) days++;
            clock.put(date, days);
            before = valueOn.apply(date);
        }
        return clock;
    }

    //The growth over the days with money in at which the value before, plus everything put in and minus everything
    //taken out, each from its own day, would add up to the value at the end (XIRR, before it's made per year).
    //Put in counts from the start of its day and taken out from the end. Only called with known amounts.
    private static BigDecimal moneyWeighted(LocalDate from, LocalDate to, Map<LocalDate, Long> clock,
                                            BigDecimal valueBefore, BigDecimal value, List<Flow> flows,
                                            List<Flow> paidOut) {
        long length = clock.get(to);
        if (length <= 0) return null;
        List<Payment> payments = new ArrayList<>();
        //From the owner's side: what goes in is negative, what comes back positive
        payments.add(new Payment(-valueBefore.doubleValue(), 0));
        for (Flow flow : flows) {
            LocalDate counted = flow.amount().signum() > 0 ? flow.date().minusDays(1) : flow.date();
            payments.add(new Payment(-flow.amount().doubleValue(), clock.getOrDefault(counted, 0L)));
        }
        paidOut.forEach(flow -> payments.add(new Payment(flow.amount().doubleValue(), clock.get(flow.date()))));
        payments.add(new Payment(value.doubleValue(), length));
        if (payments.stream().noneMatch(payment -> payment.amount() <= -1)) return null;

        //Solved for the logarithm of the growth, by halving the range where the answer is
        DoubleUnaryOperator worthAtStart = logGrowth -> payments.stream()
                .mapToDouble(payment -> payment.amount() * Math.exp(-logGrowth * payment.day() / length)).sum();
        double low = -10;
        double high = 10;
        if (Math.signum(worthAtStart.applyAsDouble(low)) == Math.signum(worthAtStart.applyAsDouble(high))) return null;
        for (int step = 0; step < 200; step++) {
            double middle = (low + high) / 2;
            if (Math.signum(worthAtStart.applyAsDouble(middle)) == Math.signum(worthAtStart.applyAsDouble(low))) {
                low = middle;
            } else {
                high = middle;
            }
        }
        return BigDecimal.valueOf(Math.expm1((low + high) / 2) * 100).setScale(2, RoundingMode.HALF_UP);
    }

    //12.34 for 12.34%
    private static BigDecimal percent(BigDecimal growth) {
        return growth.subtract(BigDecimal.ONE).multiply(HUNDRED).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal total(List<Flow> flows) {
        BigDecimal total = BigDecimal.ZERO;
        for (Flow flow : flows) total = addUnlessUnknown(total, flow.amount());
        return total;
    }

    private static BigDecimal sumOf(List<Flow> flows) {
        return flows == null ? BigDecimal.ZERO : flows.stream().map(Flow::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    //Only called once the totals are known, so there is no unknown amount left
    private static Map<LocalDate, List<Flow>> byDate(List<Flow> flows) {
        return flows.stream().collect(Collectors.groupingBy(Flow::date));
    }
}
