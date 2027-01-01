package com.trackit.investmentservice.service;

import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.model.LotSale;
import com.trackit.investmentservice.service.Performance.Flow;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

import static com.trackit.investmentservice.service.AccountHistoryService.addUnlessUnknown;
import static com.trackit.investmentservice.service.Amounts.sum;

//Belka tax for one calendar year on the accounts it's owed on, and what it's worked out from. In PLN, as the law says.
//Sales are added up over the year, dividends per instrument (BelkaTax).
//losses: negative or 0. dividends: before tax. taken: by brokers and abroad. Null amounts are unknown.
record YearlyTax(BigDecimal gains, BigDecimal losses, BigDecimal dividends, BigDecimal taken, BigDecimal toPay) {

    static YearlyTax of(List<AccountHistory> accounts, int year) {
        Predicate<LocalDate> inYear = date -> date.getYear() == year;
        List<AccountHistory> taxed = accounts.stream().filter(YearlyTax::isOwedOn).toList();
        List<LotSale> sales = taxed.stream().flatMap(account -> account.sales().stream())
                .filter(sale -> inYear.test(sale.getSoldOn()) && BelkaTax.isOwedOn(sale)).toList();
        //Lots don't fit together until an import is over
        boolean importing = taxed.stream().anyMatch(AccountHistory::importing);
        BigDecimal gains = importing ? null : sum(sales, sale -> profit(sale, BigDecimal.ZERO::max));
        BigDecimal losses = importing ? null : sum(sales, sale -> profit(sale, BigDecimal.ZERO::min));

        BigDecimal arrived = sum(taxed, account -> account.importing() ? null
                : sum(paying(account, inYear), id -> arrived(account, id, inYear)));
        BigDecimal taken = sum(taxed, account -> account.importing() ? null
                : sum(paying(account, inYear), id -> account.taxes(id, inYear, FxRates.PLN)));
        BigDecimal onDividends = sum(taxed, account -> account.importing() ? null
                : sum(paying(account, inYear), id -> BelkaTax.onDividends(
                        arrived(account, id, inYear), account.taxes(id, inYear, FxRates.PLN))));
        return new YearlyTax(gains, losses, addUnlessUnknown(arrived, taken), taken,
                BelkaTax.of(addUnlessUnknown(gains, losses), onDividends));
    }

    static boolean isOwedOn(AccountHistory account) {
        return account.account().getAccountType().taxedEachYear();
    }

    private static BigDecimal profit(LotSale sale, UnaryOperator<BigDecimal> part) {
        return sale.getLot() == null || sale.getProfitPln() == null ? null : part.apply(sale.getProfitPln());
    }

    private static List<UUID> paying(AccountHistory account, Predicate<LocalDate> inYear) {
        return account.transactions(null, inYear)
                .filter(transaction -> transaction.getInstrument() != null && !transaction.isTrade())
                .map(transaction -> transaction.getInstrument().getId()).distinct().toList();
    }

    private static BigDecimal arrived(AccountHistory account, UUID instrumentId, Predicate<LocalDate> inYear) {
        return sum(account.income(instrumentId, inYear, FxRates.PLN), Flow::amount);
    }
}
