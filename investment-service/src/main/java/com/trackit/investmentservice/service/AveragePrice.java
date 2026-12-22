package com.trackit.investmentservice.service;

import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.Lot;
import com.trackit.investmentservice.model.LotSale;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

//What one share cost on average, over time. Only trades and closing an account change it, so only those days have an entry.
//Without fees, so that it can be compared with the price
class AveragePrice {

    //A null price is unknown, or there was nothing left to have one
    private final NavigableMap<LocalDate, BigDecimal> prices = new TreeMap<>();

    //currency: what the instrument trades in. Prices in another one can't be averaged with it.
    //accounts: the ones the lots are in, for when shares left them
    static AveragePrice of(List<AccountHistory> accounts, List<Lot> lots, List<LotSale> sales, SplitHistory splits,
                           String currency) {
        Map<UUID, AccountHistory> byId = accounts.stream()
                .collect(Collectors.toMap(account -> account.account().getId(), account -> account));
        Map<UUID, List<LotSale>> salesByLot = sales.stream().filter(sale -> sale.getLot() != null)
                .collect(Collectors.groupingBy(sale -> sale.getLot().getId()));
        AveragePrice average = new AveragePrice();
        Stream<LocalDate> closed = accounts.stream()
                .filter(account -> !account.account().isActive() && !account.history().days().isEmpty())
                .map(account -> account.history().days().getLast().date().plusDays(1));
        Stream.of(lots.stream().map(Lot::getOpenedOn),
                        sales.stream().map(sale -> byId.get(sale.getAccount().getId()).leftOn(sale)), closed)
                .flatMap(dates -> dates).distinct()
                .forEach(date -> average.prices.put(date, calculate(date, byId, lots, salesByLot, splits, currency)));
        return average;
    }

    BigDecimal on(LocalDate date) {
        Map.Entry<LocalDate, BigDecimal> entry = prices.floorEntry(date);
        return entry == null ? null : entry.getValue();
    }

    private static BigDecimal calculate(LocalDate date, Map<UUID, AccountHistory> accounts, List<Lot> lots,
                                        Map<UUID, List<LotSale>> salesByLot, SplitHistory splits, String currency) {
        BigDecimal quantity = BigDecimal.ZERO;
        BigDecimal paid = BigDecimal.ZERO;
        for (Lot lot : lots) {
            AccountHistory account = accounts.get(lot.getAccount().getId());
            if (lot.getOpenedOn().isAfter(date) || account.endedBefore(date)) continue;
            BigDecimal left = lot.getQuantity();
            for (LotSale sale : salesByLot.getOrDefault(lot.getId(), List.of())) {
                if (!account.leftOn(sale).isAfter(date)) {
                    left = left.subtract(splits.quantityToday(sale.getQuantity(), sale.getSoldOn()));
                }
            }
            //Less than this is left over from rounding after a split
            if (left.compareTo(AccountHistoryService.NOTHING_HELD) < 0) continue;

            InvestmentTransaction purchase = lot.getTransaction();
            if (currency == null || purchase.getPrice() == null || !Objects.equals(purchase.getPriceCurrency(), currency)) return null;
            quantity = quantity.add(left);
            paid = paid.add(left.multiply(splits.priceToday(purchase.getPrice(), lot.getOpenedOn())));
        }
        return quantity.signum() == 0 ? null : paid.divide(quantity, 4, RoundingMode.HALF_UP);
    }
}
