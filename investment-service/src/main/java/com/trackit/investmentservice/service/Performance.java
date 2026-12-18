package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.PerformanceResponseDTO;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.trackit.investmentservice.service.AccountHistoryService.addUnlessUnknown;
import static com.trackit.investmentservice.service.Amounts.minus;
import static com.trackit.investmentservice.service.Amounts.money;

//How much something earned between the end of one day and the end of another. Null amounts are unknown.
//The returns are time-weighted: how much each złoty earned while it was in, so new money is never a gain
//and putting money in just before a fall or a rise doesn't change them.
record Performance(BigDecimal value, BigDecimal putIn, BigDecimal earned, BigDecimal returnPct,
                   BigDecimal priceReturnPct, BigDecimal dividends, BigDecimal taxes) {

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
        if (earned != null && dividendsTotal != null) {
            Growth growth = chained(from, to, valueOn, byDate(flows), byDate(paidOut), byDate(dividends));
            if (growth != null) {
                returnPct = percent(growth.total());
                priceReturnPct = percent(growth.priceOnly());
            }
        }
        return new Performance(value, putIn, earned, returnPct, priceReturnPct, dividendsTotal, taxes);
    }

    static Performance unknown(BigDecimal value) {
        return new Performance(value, null, null, null, null, null, null);
    }

    PerformanceResponseDTO toDTO() {
        PerformanceResponseDTO response = new PerformanceResponseDTO();
        response.setValue(money(value));
        response.setPutIn(money(putIn));
        response.setEarned(money(earned));
        response.setReturnPct(Objects.toString(returnPct, null));
        response.setPriceReturnPct(Objects.toString(priceReturnPct, null));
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
