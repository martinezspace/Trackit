package com.trackit.investmentservice.service;

import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.service.AccountHistoryService.Position;
import com.trackit.investmentservice.service.Performance.Flow;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static com.trackit.investmentservice.service.Amounts.sum;

//What one instrument earned. The table and the instrument's own page both use this, so they always agree.
final class InstrumentPerformance {

    private InstrumentPerformance() {}

    static Performance of(List<AccountHistory> accounts, UUID instrumentId, Period period) {
        BigDecimal value = sum(accounts, account -> valueOf(account, account.position(instrumentId, period.to())));
        if (accounts.stream().anyMatch(account -> account.soldUnknownShares(period, instrumentId))) {
            return Performance.unknown(value);
        }
        List<Flow> trades = accounts.stream()
                .flatMap(account -> account.transactions(instrumentId, period::covers)
                        .filter(InvestmentTransaction::isTrade)
                        .map(trade -> new Flow(trade.getTransactionDate(), account.inPln(trade))))
                .toList();
        return Performance.between(period.from(), period.to(),
                sum(accounts, account -> valueOf(account, account.position(instrumentId, period.from()))), value, trades,
                income(accounts, instrumentId, period),
                date -> accounts.stream().anyMatch(account -> account.position(instrumentId, date) != null));
    }

    static BigDecimal income(List<AccountHistory> accounts, UUID instrumentId, Period period) {
        return sum(accounts, account -> account.importing() ? null : account.income(instrumentId, period::covers));
    }

    //Nothing held is worth 0, while something held without a price is unknown
    private static BigDecimal valueOf(AccountHistory account, Position position) {
        if (account.importing()) return null;
        return position == null ? BigDecimal.ZERO : position.value();
    }
}
