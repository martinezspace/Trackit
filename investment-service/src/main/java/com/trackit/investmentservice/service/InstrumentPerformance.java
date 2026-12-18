package com.trackit.investmentservice.service;

import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.service.AccountHistoryService.Position;
import com.trackit.investmentservice.service.Performance.Flow;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static com.trackit.investmentservice.service.Amounts.sum;

//What one instrument earned. The table and the instrument's own page both use this, so they always agree.
final class InstrumentPerformance {

    private InstrumentPerformance() {}

    static Performance of(List<AccountHistory> accounts, UUID instrumentId, Period period) {
        if (accounts.stream().anyMatch(account -> account.soldUnknownShares(period, instrumentId))) {
            return Performance.unknown(sum(accounts, account -> valueOf(account, account.position(instrumentId, period.to()))));
        }
        List<Flow> trades = accounts.stream()
                .flatMap(account -> account.transactions(instrumentId, period::covers)
                        .filter(InvestmentTransaction::isTrade)
                        .map(account::trade))
                .toList();
        //Dividends leave the instrument for the account's cash, so they are paid out as well as received
        List<Flow> income = income(accounts, instrumentId, period);
        return Performance.between(period.from(), period.to(),
                date -> sum(accounts, account -> valueOf(account, account.position(instrumentId, date))),
                trades, income, income, sum(accounts, account -> account.taxes(instrumentId, period::covers)));
    }

    //Unknown while an account is importing
    static List<Flow> income(List<AccountHistory> accounts, UUID instrumentId, Period period) {
        return accounts.stream()
                .flatMap(account -> account.importing()
                        ? Stream.of(new Flow(period.to(), null))
                        : account.income(instrumentId, period::covers).stream())
                .toList();
    }

    //Nothing held is worth 0, while something held without a price is unknown
    private static BigDecimal valueOf(AccountHistory account, Position position) {
        if (account.importing()) return null;
        return position == null ? BigDecimal.ZERO : position.value();
    }
}
