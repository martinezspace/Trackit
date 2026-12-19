package com.trackit.investmentservice.service;

import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.service.AccountHistoryService.Position;
import com.trackit.investmentservice.service.Performance.Flow;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static com.trackit.investmentservice.service.Amounts.sum;

//What one instrument, or several together, earned. The table and the instrument's own page both use this, so they
//always agree.
final class InstrumentPerformance {

    private InstrumentPerformance() {}

    static Performance of(List<AccountHistory> accounts, UUID instrumentId, Period period) {
        return of(accounts, List.of(instrumentId), period);
    }

    //As if they were one instrument
    static Performance of(List<AccountHistory> accounts, Collection<UUID> instrumentIds, Period period) {
        if (soldUnknownShares(accounts, instrumentIds, period)) {
            return Performance.unknown(valueOf(accounts, instrumentIds, period.to()));
        }
        List<Flow> trades = trades(accounts, instrumentIds, period);
        //Dividends leave the instrument for the account's cash, so they are paid out as well as received
        List<Flow> income = instrumentIds.stream()
                .flatMap(instrumentId -> income(accounts, instrumentId, period).stream()).toList();
        return Performance.between(period.from(), period.to(),
                date -> sum(accounts, account -> valueOf(account, instrumentIds, date)),
                trades, income, income, sum(accounts, account -> sum(instrumentIds.stream().toList(),
                        instrumentId -> account.taxes(instrumentId, period::covers))));
    }

    //More was sold than TrackIt knows was bought, so what was paid is unknown
    static boolean soldUnknownShares(List<AccountHistory> accounts, Collection<UUID> instrumentIds, Period period) {
        return accounts.stream().anyMatch(account -> instrumentIds.stream()
                .anyMatch(instrumentId -> account.soldUnknownShares(period, instrumentId)));
    }

    //Money that went into them, or came out of them when negative, through trades during the period
    static List<Flow> trades(List<AccountHistory> accounts, Collection<UUID> instrumentIds, Period period) {
        return accounts.stream()
                .flatMap(account -> instrumentIds.stream()
                        .flatMap(instrumentId -> account.transactions(instrumentId, period::covers))
                        .filter(InvestmentTransaction::isTrade)
                        .map(account::trade))
                .toList();
    }

    static BigDecimal valueOf(List<AccountHistory> accounts, Collection<UUID> instrumentIds, LocalDate date) {
        return sum(accounts, account -> valueOf(account, instrumentIds, date));
    }

    //Unknown while an account is importing
    static List<Flow> income(List<AccountHistory> accounts, UUID instrumentId, Period period) {
        return accounts.stream()
                .flatMap(account -> account.importing()
                        ? Stream.of(new Flow(period.to(), null))
                        : account.income(instrumentId, period::covers).stream())
                .toList();
    }

    private static BigDecimal valueOf(AccountHistory account, Collection<UUID> instrumentIds, LocalDate date) {
        return sum(instrumentIds.stream().toList(), instrumentId -> valueOf(account, account.position(instrumentId, date)));
    }

    //Nothing held is worth 0, while something held without a price is unknown
    private static BigDecimal valueOf(AccountHistory account, Position position) {
        if (account.importing()) return null;
        return position == null ? BigDecimal.ZERO : position.value();
    }
}
