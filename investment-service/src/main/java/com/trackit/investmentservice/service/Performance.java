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
//returnPct is time-weighted: how much each złoty earned while it was in, so new money is never a gain
//and putting money in just before a fall or a rise doesn't change it.
//putInReturnPct is what was earned as a share of the money put to work: what was in at the start, plus what was
//put in during the period. It doesn't count when the money went in, so it always has the size and sign of the
//amount earned, and adding up two things always gives a return between theirs.
//investedDays: how many days of the period had money in them. Only those count for returns per year.
record Performance(BigDecimal value, BigDecimal putIn, BigDecimal earned, BigDecimal returnPct,
                   BigDecimal priceReturnPct, BigDecimal putInReturnPct, BigDecimal pricePutInReturnPct,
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
        BigDecimal putInReturnPct = null;
        BigDecimal pricePutInReturnPct = null;
        Long investedDays = null;
        if (earned != null && dividendsTotal != null) {
            Growth growth = chained(from, to, valueOn, byDate(flows), byDate(paidOut), byDate(dividends));
            if (growth != null) {
                returnPct = percent(growth.total());
                priceReturnPct = percent(growth.priceOnly());
            }
            investedDays = investedDays(from, to, valueOn, byDate(flows));
            BigDecimal putToWork = putToWork(valueBefore, byDate(flows));
            putInReturnPct = share(earned, putToWork);
            //Without dividends, they aren't earned
            pricePutInReturnPct = share(earned.subtract(dividendsTotal), putToWork);
        }
        return new Performance(value, putIn, earned, returnPct, priceReturnPct, putInReturnPct,
                pricePutInReturnPct, investedDays, dividendsTotal, taxes);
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
        response.setPutInReturnPct(Objects.toString(putInReturnPct, null));
        response.setPricePutInReturnPct(Objects.toString(pricePutInReturnPct, null));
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

    //The number of days with money in, from the start of the period until the end of each day. A day counts when
    //something was in at the start of it or was put in during it, as in the time-weighted return.
    //A time-weighted return per year is spread over these, so years with nothing in don't make it smaller.
    private static long investedDays(LocalDate from, LocalDate to, Function<LocalDate, BigDecimal> valueOn,
                                     Map<LocalDate, List<Flow>> flows) {
        long days = 0;
        BigDecimal before = valueOn.apply(from);
        for (LocalDate date = from.plusDays(1); !date.isAfter(to); date = date.plusDays(1)) {
            boolean putIn = flows.getOrDefault(date, List.of()).stream().anyMatch(flow -> flow.amount().signum() > 0);
            //An unknown value may have been something
            if (before == null || before.compareTo(BigDecimal.ONE) >= 0 || putIn) days++;
            before = valueOn.apply(date);
        }
        return days;
    }

    //What was in at the start, plus what was put in on each day that more went in than came out.
    //By day, so that money moved between two of the user's accounts that are added up together counts once.
    private static BigDecimal putToWork(BigDecimal valueBefore, Map<LocalDate, List<Flow>> flows) {
        BigDecimal total = valueBefore;
        for (List<Flow> day : flows.values()) {
            BigDecimal net = sumOf(day);
            if (net.signum() > 0) total = total.add(net);
        }
        return total;
    }

    //Null when nothing was ever in
    private static BigDecimal share(BigDecimal amount, BigDecimal of) {
        if (of.compareTo(BigDecimal.ONE) < 0) return null;
        return amount.multiply(HUNDRED).divide(of, 2, RoundingMode.HALF_UP);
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
