package com.trackit.investmentservice.service;

import com.trackit.investmentservice.model.InstrumentPrice;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.PriceHistory;
import com.trackit.investmentservice.model.StockSplit;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

//Every known price of one instrument. A price counts until there is a newer one.
class PriceTimeline {

    private final NavigableMap<LocalDate, InstrumentPrice> prices = new TreeMap<>();
    private final SplitHistory splits;

    PriceTimeline(Collection<PriceHistory> marketPrices, Collection<InvestmentTransaction> trades,
                  List<StockSplit> splits) {
        this.splits = new SplitHistory(splits);
        //The last trade of a day wins, and a market price wins over any trade
        trades.stream()
                //What was once paid for moved shares isn't what they cost that day
                .filter(trade -> !trade.isMovedIn())
                .filter(trade -> trade.getPrice() != null && trade.getPrice().signum() > 0)
                .filter(trade -> trade.getPriceCurrency() != null)
                .sorted(Comparator.comparing(InvestmentTransaction::getTransactionTime,
                        Comparator.nullsFirst(Comparator.<LocalTime>naturalOrder())))
                .forEach(trade -> add(trade.getTransactionDate(), trade.getPrice(), trade.getPriceCurrency(),
                        InstrumentPrice.Source.TRADE));
        marketPrices.forEach(price -> add(price.getPriceDate(), price.getClosePrice(), price.getCurrency(),
                InstrumentPrice.Source.MARKET));
    }

    //The prices here are in shares of today, after these splits
    SplitHistory splits() {
        return splits;
    }

    Optional<InstrumentPrice> on(LocalDate date) {
        return Optional.ofNullable(prices.floorEntry(date)).map(NavigableMap.Entry::getValue);
    }

    //What shares traded on a day were worth at that day's price, in the price's currency
    record Worth(BigDecimal amount, String currency) {}

    Optional<Worth> worth(BigDecimal quantity, LocalDate date) {
        return on(date).map(price -> new Worth(splits.quantityToday(quantity, date).multiply(price.amount()), price.currency()));
    }

    Optional<InstrumentPrice> first() {
        return Optional.ofNullable(prices.firstEntry()).map(NavigableMap.Entry::getValue);
    }

    Optional<InstrumentPrice> latest() {
        return Optional.ofNullable(prices.lastEntry()).map(NavigableMap.Entry::getValue);
    }

    Set<String> currencies() {
        return prices.values().stream().map(InstrumentPrice::currency).collect(Collectors.toSet());
    }

    //Otherwise a price from before a 10-for-1 split would make the holding look ten times as valuable
    private void add(LocalDate date, BigDecimal amount, String currency, InstrumentPrice.Source source) {
        prices.put(date, new InstrumentPrice(date, splits.priceToday(amount, date), currency, source));
    }
}
