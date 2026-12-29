package com.trackit.investmentservice.service;

import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.service.AccountHistoryService.Day;
import com.trackit.investmentservice.service.AccountHistoryService.Position;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.trackit.investmentservice.model.TransactionType.DEPOSIT;
import static com.trackit.investmentservice.model.TransactionType.WITHDRAWAL;
import static com.trackit.investmentservice.service.AccountHistoryService.addUnlessUnknown;
import static com.trackit.investmentservice.service.Amounts.minus;
import static com.trackit.investmentservice.service.Amounts.sum;

//An estimate of the yearly tax on an OKI: a small percentage of what it was worth on average, whether it earned or lost.
//From the act of 3 July 2026 (Dz.U. 2026 item 1098), articles 23-26 and 43. In PLN, and null amounts are unknown.
//Treasury savings bonds are tax-free only up to 25,000 of the 100,000. Bank savings are too, but aren't told apart yet.
//The law values foreign money at the NBP rate of the day before. Here it's the day's own, as everywhere in the app.
final class OkiTax {

    static final int FIRST_YEAR = 2027;

    //Of all of a person's OKIs together. It goes up with prices from 2030, announced by the end of November before.
    static final BigDecimal TAX_FREE = new BigDecimal("100000");

    //How much of it savings can use
    static final BigDecimal TAX_FREE_SAVINGS = new BigDecimal("25000");

    //19% of the NBP reference rate on 31 October of the year before, announced by the end of November.
    //2027 is set in the act itself. A missing year hasn't been announced, so its tax is unknown.
    private static final Map<Integer, BigDecimal> RATES = Map.of(2027, new BigDecimal("0.0085"));

    private static final int SCALE = 10;

    private OkiTax() {
    }

    enum Part { TAX_FREE, SAVINGS, TAXED }

    //What an account was worth on average, split into what can be tax-free, savings and what is always taxed
    record Average(BigDecimal taxFree, BigDecimal savings, BigDecimal taxed) {

        static final Average NOTHING = new Average(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        static final Average UNKNOWN = new Average(null, null, null);

        Average plus(Average other) {
            return new Average(addUnlessUnknown(taxFree, other.taxFree), addUnlessUnknown(savings, other.savings),
                    addUnlessUnknown(taxed, other.taxed));
        }

        BigDecimal total() {
            return addUnlessUnknown(addUnlessUnknown(taxFree, savings), taxed);
        }

        //Before the limit of all of it together. Savings above their own limit are taxed.
        BigDecimal canBeTaxFree() {
            return savings == null ? null : addUnlessUnknown(taxFree, savings.min(TAX_FREE_SAVINGS));
        }
    }

    static BigDecimal rate(int year) {
        return RATES.get(year);
    }

    //average: of all the OKIs, added up. Null when unknown.
    static BigDecimal of(Average average, BigDecimal rate) {
        if (rate == null || average.total() == null) return null;
        BigDecimal taxFree = average.canBeTaxFree().min(TAX_FREE);
        return average.total().subtract(taxFree).multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }

    //Over the days of the year the account existed, so an account opened in December is taxed like one open all year.
    //It's known from its first transaction. account has to be in PLN.
    static Average average(AccountHistory account, int year, Function<UUID, Part> partOf) {
        if (account.importing()) return Average.UNKNOWN;
        List<Day> days = account.history().days().stream().filter(day -> day.date().getYear() == year).toList();
        if (days.isEmpty()) return Average.NOTHING;

        Average sums = days.stream().map(day -> worth(day, partOf)).reduce(Average.NOTHING, Average::plus);
        BigDecimal total = sums.total();
        BigDecimal passedThrough = passedThrough(account, year);
        if (total == null || passedThrough == null) return Average.UNKNOWN;
        if (total.signum() <= 0) return Average.NOTHING;

        //Money that only passed through counts as well, shared between the parts as they stand to each other
        BigDecimal each = total.add(passedThrough)
                .divide(total.multiply(BigDecimal.valueOf(days.size())), SCALE + 10, RoundingMode.HALF_UP);
        return new Average(sums.taxFree().multiply(each).setScale(SCALE, RoundingMode.HALF_UP),
                sums.savings().multiply(each).setScale(SCALE, RoundingMode.HALF_UP),
                sums.taxed().multiply(each).setScale(SCALE, RoundingMode.HALF_UP));
    }

    //Money in PLN can be tax-free, in any other currency it can't
    private static Average worth(Day day, Function<UUID, Part> partOf) {
        BigDecimal taxFree = day.zloty();
        BigDecimal savings = BigDecimal.ZERO;
        BigDecimal taxed = minus(day.cash(), day.zloty());
        for (Map.Entry<UUID, Position> held : day.positions().entrySet()) {
            BigDecimal value = held.getValue().value();
            switch (partOf.apply(held.getKey())) {
                case TAX_FREE -> taxFree = addUnlessUnknown(taxFree, value);
                case SAVINGS -> savings = addUnlessUnknown(savings, value);
                case TAXED -> taxed = addUnlessUnknown(taxed, value);
            }
        }
        return new Average(taxFree, savings, taxed);
    }

    //Paid in and taken out again on the same day, which no value at the end of a day shows (art. 23.4)
    private static BigDecimal passedThrough(AccountHistory account, int year) {
        Map<LocalDate, List<InvestmentTransaction>> moves = account.transactions(null, date -> date.getYear() == year)
                .filter(move -> move.getTransactionType() == DEPOSIT || move.getTransactionType() == WITHDRAWAL)
                .collect(Collectors.groupingBy(InvestmentTransaction::getTransactionDate));
        return sum(List.copyOf(moves.values()), day -> {
            BigDecimal in = sum(day.stream().filter(move -> move.getTransactionType() == DEPOSIT).toList(),
                    move -> account.amount(move, FxRates.PLN));
            BigDecimal out = sum(day.stream().filter(move -> move.getTransactionType() == WITHDRAWAL).toList(),
                    move -> account.amount(move, FxRates.PLN));
            return in == null || out == null ? null : in.min(out.negate());
        });
    }
}
