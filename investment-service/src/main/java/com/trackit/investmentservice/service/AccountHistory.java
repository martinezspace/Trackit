package com.trackit.investmentservice.service;

import java.util.Comparator;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.Lot;
import com.trackit.investmentservice.model.LotSale;
import com.trackit.investmentservice.service.AccountHistoryService.Day;
import com.trackit.investmentservice.service.AccountHistoryService.History;
import com.trackit.investmentservice.service.AccountHistoryService.Position;
import com.trackit.investmentservice.service.Performance.Flow;
import com.trackit.investmentservice.model.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static com.trackit.investmentservice.service.AccountHistoryService.addUnlessUnknown;
import static com.trackit.investmentservice.service.Amounts.sum;

//One account with everything its numbers are worked out from, in the user's main currency.
//Polish tax and yearly limits are in PLN by law, so those ask for PLN.
record AccountHistory(InvestmentAccount account, History history, List<LotSale> sales, boolean importing,
                      String currency) {

    static final Comparator<InvestmentTransaction> NEWEST_FIRST =
            Comparator.comparing(InvestmentTransaction::getTransactionDate)
                    .thenComparing(InvestmentTransaction::getTransactionTime,
                            Comparator.nullsFirst(Comparator.naturalOrder()))
                    .reversed();

    //Null on days before the first transaction.
    //After a closed account's last day it holds nothing, as if what was left had been taken out that day.
    Day on(LocalDate date) {
        if (history.days().isEmpty()) return null;
        long index = ChronoUnit.DAYS.between(history.days().getFirst().date(), date);
        if (index < 0) return null;
        if (index < history.days().size()) return history.days().get((int) index);
        Day last = history.days().getLast();
        BigDecimal total = last.total();
        return new Day(date, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                total == null || last.netDeposits() == null ? null : last.netDeposits().subtract(total), null, Map.of());
    }

    //Whether it counts during a period: open, or closed after the period began with something on it before
    boolean countsIn(Period period) {
        return account.isActive() || !history.days().isEmpty()
                && history.days().getLast().date().isAfter(period.from());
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

    //What instruments paid out, after tax, on the day it came. Brokers write the tax in the same row or in one of its own.
    List<Flow> income(UUID instrumentId, Predicate<LocalDate> dates) {
        return income(instrumentId, dates, currency);
    }

    List<Flow> income(UUID instrumentId, Predicate<LocalDate> dates, String in) {
        return transactions(instrumentId, dates)
                .filter(transaction -> transaction.getInstrument() != null && !transaction.isTrade())
                .map(transaction -> new Flow(transaction.getTransactionDate(), amount(transaction, in)))
                .toList();
    }

    //Money put into an instrument, or taken out of it when negative
    Flow trade(InvestmentTransaction trade) {
        LocalDate date = history.countsOn(trade);
        BigDecimal worth = trade.isMoved()
                ? AccountHistoryService.worthWhenMoved(trade, date, history.prices(), currency, history.rates())
                : null;
        if (worth == null) return new Flow(date, amount(trade, currency));
        return new Flow(date, trade.isMovedOut() ? worth.negate() : worth);
    }

    //The trades of one instrument that count in a period
    Stream<InvestmentTransaction> trades(UUID instrumentId, Period period) {
        return transactions(instrumentId, date -> true).filter(InvestmentTransaction::isTrade)
                .filter(trade -> period.covers(history.countsOn(trade)));
    }

    //The day shares were sold, or for moved ones the day they arrived at the other broker
    LocalDate leftOn(LotSale sale) {
        return sale.isMovedOut() ? history.countsOn(sale.getSaleTransaction()) : sale.getSoldOn();
    }

    //A closed account's shares stop counting after its last day, although its lots are still there
    boolean endedBefore(LocalDate date) {
        return !account.isActive() && (history.days().isEmpty() || history.days().getLast().date().isBefore(date));
    }

    //Money paid into the account in one calendar year, which yearly limits such as IKE's count. In PLN. Unknown when
    //the broker's file has only trades, and for bonds: a purchase can be paid with what an earlier sale brought.
    BigDecimal paidIn(int year) {
        if (importing || account.hasOnlyTrades() || account.holdsBonds()) return null;
        return sum(transactions(null, date -> date.getYear() == year)
                .filter(transaction -> transaction.getTransactionType() == TransactionType.DEPOSIT).toList(),
                transaction -> amount(transaction, FxRates.PLN));
    }

    //Taken by the broker: rows of their own, and what was taken off other rows before they arrived
    BigDecimal taxes(UUID instrumentId, Predicate<LocalDate> dates) {
        return taxes(instrumentId, dates, currency);
    }

    BigDecimal taxes(UUID instrumentId, Predicate<LocalDate> dates, String in) {
        if (importing) return null;
        return sum(transactions(instrumentId, dates).toList(), transaction -> {
            BigDecimal taxed = transaction.getTax() == null || transaction.getTax().signum() == 0
                    ? BigDecimal.ZERO
                    : history.rates().convertTrade(transaction.getTax(), transaction.getTaxCurrency() != null
                            ? transaction.getTaxCurrency() : transaction.getCurrency(), in,
                            transaction.getTransactionDate()).orElse(null);
            if (transaction.getTransactionType() != TransactionType.TAX) return taxed;
            BigDecimal row = amount(transaction, in);
            return row == null ? null : addUnlessUnknown(taxed, row.negate());
        });
    }

    //Fees written in the broker's file, as rows of their own or beside a trade
    BigDecimal fees(Predicate<LocalDate> dates) {
        if (importing) return null;
        return sum(transactions(null, dates).toList(), transaction -> {
            BigDecimal beside = transaction.getFee() == null || transaction.getFee().signum() == 0
                    ? BigDecimal.ZERO
                    : history.rates().convertTrade(transaction.getFee(), transaction.getCurrency(), currency,
                            transaction.getTransactionDate()).orElse(null);
            if (transaction.getTransactionType() != TransactionType.FEE) return beside;
            BigDecimal row = amount(transaction, currency);
            return row == null ? null : addUnlessUnknown(beside, row.negate());
        });
    }

    //What the broker paid for money that waited on the account
    BigDecimal interestOnCash(Predicate<LocalDate> dates) {
        if (importing) return null;
        return sum(transactions(null, dates).filter(transaction -> transaction.getInstrument() == null
                        && transaction.getTransactionType() == TransactionType.INTEREST).toList(),
                transaction -> amount(transaction, currency));
    }

    //Of one instrument, or all of them when it's null
    Stream<InvestmentTransaction> transactions(UUID instrumentId, Predicate<LocalDate> dates) {
        return history.transactions().stream()
                .filter(transaction -> dates.test(transaction.getTransactionDate()))
                .filter(transaction -> instrumentId == null || transaction.getInstrument() != null
                        && transaction.getInstrument().getId().equals(instrumentId));
    }

    //For a trade the money put into the instrument, for anything else the money it brought in
    BigDecimal amount(InvestmentTransaction transaction, String in) {
        boolean negative = switch (transaction.getTransactionType()) {
            case SELL, TRANSFER_OUT, FEE, TAX, WITHDRAWAL, CONVERSION_OUT -> true;
            case BUY, TRANSFER_IN, DIVIDEND, INTEREST, DEPOSIT, CONVERSION_IN -> false;
        };
        return history.rates().convertTrade(transaction.getAmount(), transaction.getCurrency(), in,
                        transaction.getTransactionDate())
                .map(amount -> negative ? amount.negate() : amount)
                .orElse(null);
    }

    //What is still held of a purchase cost, at the rate of the day it was bought
    BigDecimal remainingCost(Lot lot) {
        return cost(lot, lot.getRemainingCost(), lot.getRemainingCostPln());
    }

    //What the shares held at the end of a day cost. Those that left later still counted then.
    BigDecimal costOfHeld(UUID instrumentId, List<Lot> lots, LocalDate date) {
        BigDecimal remaining = sum(lots.stream()
                .filter(lot -> lot.getInstrument().getId().equals(instrumentId) && !lot.getOpenedOn().isAfter(date))
                .toList(), this::remainingCost);
        BigDecimal leftLater = sum(sales.stream()
                .filter(sale -> sale.getLot() != null && sale.getInstrument().getId().equals(instrumentId))
                .filter(sale -> !sale.getLot().getOpenedOn().isAfter(date) && leftOn(sale).isAfter(date))
                .toList(), sale -> cost(sale.getLot(), sale.getCost(), sale.getCostPln()));
        return addUnlessUnknown(remaining, leftLater);
    }

    private BigDecimal cost(Lot lot, BigDecimal cost, BigDecimal costPln) {
        if (FxRates.PLN.equals(currency)) return costPln;
        if (cost == null) return null;
        return history.rates().convertTrade(cost, lot.getCurrency(), currency, lot.getOpenedOn()).orElse(null);
    }

    //Each side at the rate of its own day. Null when the purchase isn't known.
    BigDecimal profit(LotSale sale) {
        if (sale.getLot() == null) return null;
        if (sale.isMovedOut()) return BigDecimal.ZERO;
        if (FxRates.PLN.equals(currency)) return sale.getProfitPln();
        BigDecimal proceeds = history.rates()
                .convertTrade(sale.getProceeds(), sale.getCurrency(), currency, sale.getSoldOn()).orElse(null);
        BigDecimal cost = cost(sale.getLot(), sale.getCost(), sale.getCostPln());
        return proceeds == null || cost == null ? null : proceeds.subtract(cost);
    }

    //Tax is owed in PLN, so it's shown at today's rate
    BigDecimal fromPln(BigDecimal pln) {
        return pln == null ? null : history.rates().convertNow(pln, FxRates.PLN, currency).orElse(null);
    }

    BigDecimal toPln(BigDecimal amount) {
        return amount == null ? null : history.rates().convertNow(amount, currency, FxRates.PLN).orElse(null);
    }
}
