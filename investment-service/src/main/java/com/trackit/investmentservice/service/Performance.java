package com.trackit.investmentservice.service;

import java.util.stream.Collectors;
import java.util.Objects;
import java.util.Map;
import com.trackit.investmentservice.dto.PerformanceResponseDTO;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Predicate;

import static com.trackit.investmentservice.service.AccountHistoryService.addUnlessUnknown;
import static com.trackit.investmentservice.service.Amounts.minus;
import static com.trackit.investmentservice.service.Amounts.money;
import static com.trackit.investmentservice.service.Amounts.percent;

//How much something earned between the end of one day and the end of another
//Null amounts are unknown. invested is the most of the user's own money that was in it at once.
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
        BigDecimal invested = valueBefore == null || putIn == null ? null : mostInvested(from, to, valueBefore, flows, held);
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

    PerformanceResponseDTO toDTO(BigDecimal dividends) {
        PerformanceResponseDTO response = new PerformanceResponseDTO();
        response.setValue(money(value));
        response.setChange(money(change));
        response.setChangePct(Objects.toString(changePct(), null));
        response.setPutIn(money(putIn));
        response.setEarned(money(earned));
        response.setReturnPct(Objects.toString(returnPct(), null));
        response.setDividends(money(dividends));
        return response;
    }

    //For shares that were only bought, this is simply what was paid for them, so the return is what a broker shows.
    //Adding up every purchase instead would count the same money again each time it's sold and reinvested.
    private static BigDecimal mostInvested(LocalDate from, LocalDate to, BigDecimal valueBefore, List<Flow> flows,
                                           Predicate<LocalDate> held) {
        Map<LocalDate, List<Flow>> byDate = flows.stream().collect(Collectors.groupingBy(Flow::date));
        BigDecimal invested = valueBefore;
        BigDecimal most = valueBefore;
        for (LocalDate date = from.plusDays(1); !date.isAfter(to); date = date.plusDays(1)) {
            BigDecimal takenOut = BigDecimal.ZERO;
            for (Flow flow : byDate.getOrDefault(date, List.of())) {
                if (flow.amount().signum() > 0) invested = invested.add(flow.amount());
                else takenOut = takenOut.add(flow.amount());
            }
            most = most.max(invested);
            //After everything was sold, what was gained or lost isn't invested any more
            invested = held.test(date) ? invested.add(takenOut) : BigDecimal.ZERO;
        }
        return most;
    }
}
