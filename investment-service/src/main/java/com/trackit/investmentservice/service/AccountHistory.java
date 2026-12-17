package com.trackit.investmentservice.service;

import java.util.Comparator;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.LotSale;
import com.trackit.investmentservice.service.AccountHistoryService.Day;
import com.trackit.investmentservice.service.AccountHistoryService.History;
import com.trackit.investmentservice.service.AccountHistoryService.Position;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static com.trackit.investmentservice.service.Amounts.sum;

//One account with everything its numbers are worked out from, in PLN
record AccountHistory(InvestmentAccount account, History history, List<LotSale> sales, boolean importing) {

    static final Comparator<InvestmentTransaction> NEWEST_FIRST =
            Comparator.comparing(InvestmentTransaction::getTransactionDate)
                    .thenComparing(InvestmentTransaction::getTransactionTime,
                            Comparator.nullsFirst(Comparator.naturalOrder()))
                    .reversed();

    //Null on days before the first transaction
    Day on(LocalDate date) {
        if (history.days().isEmpty()) return null;
        long index = ChronoUnit.DAYS.between(history.days().getFirst().date(), date);
        return index < 0 ? null : history.days().get((int) index);
    }

    //Nothing had been put in before the first transaction, so that's a real zero
    BigDecimal value(LocalDate date) {
        if (importing) return null;
        Day day = on(date);
        return day == null ? BigDecimal.ZERO : day.total();
    }

    BigDecimal cash(LocalDate date) {
        if (importing) return null;
        Day day = on(date);
        return day == null ? BigDecimal.ZERO : day.cash();
    }

    BigDecimal netDeposits(LocalDate date) {
        if (importing) return null;
        Day day = on(date);
        return day == null ? BigDecimal.ZERO : day.netDeposits();
    }

    Position position(UUID instrumentId, LocalDate date) {
        Day day = on(date);
        return day == null ? null : day.positions().get(instrumentId);
    }

    //Shares sold without a known purchase were missing from every earlier value
    boolean soldUnknownShares(Period period, UUID instrumentId) {
        return sales.stream().anyMatch(sale -> sale.getLot() == null && period.covers(sale.getSoldOn())
                && (instrumentId == null || sale.getInstrument().getId().equals(instrumentId)));
    }

    //What instruments paid out, after tax. Brokers write the tax in the same row or in one of its own.
    BigDecimal income(UUID instrumentId, Predicate<LocalDate> dates) {
        return sum(transactions(instrumentId, dates)
                .filter(transaction -> transaction.getInstrument() != null && !transaction.isTrade()).toList(), this::inPln);
    }

    //Of one instrument, or all of them when it's null
    Stream<InvestmentTransaction> transactions(UUID instrumentId, Predicate<LocalDate> dates) {
        return history.transactions().stream()
                .filter(transaction -> dates.test(transaction.getTransactionDate()))
                .filter(transaction -> instrumentId == null || transaction.getInstrument() != null
                        && transaction.getInstrument().getId().equals(instrumentId));
    }

    //For a trade the money put into the instrument, for anything else the money it brought in
    BigDecimal inPln(InvestmentTransaction transaction) {
        boolean negative = switch (transaction.getTransactionType()) {
            case SELL, FEE, TAX, WITHDRAWAL -> true;
            case BUY, TRANSFER_IN, DIVIDEND, INTEREST, DEPOSIT -> false;
        };
        return history.rates().convertTrade(transaction.getAmount(), transaction.getCurrency(), FxRates.PLN,
                        transaction.getTransactionDate())
                .map(amount -> negative ? amount.negate() : amount)
                .orElse(null);
    }
}
