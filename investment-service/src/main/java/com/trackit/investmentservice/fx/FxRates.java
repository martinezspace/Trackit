package com.trackit.investmentservice.fx;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;

//Rates loaded for one calculation. Everything goes through PLN, because NBP only publishes rates to PLN.
//An empty result means the rate is unknown. Never replace it with 1 or 0.
public class FxRates {

    public static final String PLN = "PLN";

    private static final int RATE_SCALE = 12;

    private final Map<String, NavigableMap<LocalDate, BigDecimal>> byCurrency = new HashMap<>();
    private final LocalDate completeUntil;

    //completeUntil: every rate published up to this day is in the collection
    public FxRates(Collection<FxRate> rates, LocalDate completeUntil) {
        this.completeUntil = completeUntil;
        rates.forEach(rate -> byCurrency
                .computeIfAbsent(rate.currency(), currency -> new TreeMap<>())
                .put(rate.date(), rate.plnRate()));
    }

    //For trades: the last rate published before the trade date
    public Optional<BigDecimal> convertTrade(BigDecimal amount, String from, String to, LocalDate tradeDate) {
        if (from.equals(to)) return Optional.of(amount);
        return convert(amount, lastBefore(from, tradeDate), lastBefore(to, tradeDate));
    }

    //For the value on a past day: the last rate published by the end of it
    public Optional<BigDecimal> convertOn(BigDecimal amount, String from, String to, LocalDate date) {
        if (from.equals(to)) return Optional.of(amount);
        return convert(amount, lastUntil(from, date), lastUntil(to, date));
    }

    //For today's value: the newest rate there is
    public Optional<BigDecimal> convertNow(BigDecimal amount, String from, String to) {
        if (from.equals(to)) return Optional.of(amount);
        return convert(amount, newest(from), newest(to));
    }

    private Optional<BigDecimal> convert(BigDecimal amount, Optional<BigDecimal> from, Optional<BigDecimal> to) {
        if (from.isEmpty() || to.isEmpty()) return Optional.empty();
        return Optional.of(amount.multiply(from.get()).divide(to.get(), RATE_SCALE, RoundingMode.HALF_UP));
    }

    private Optional<BigDecimal> lastBefore(String currency, LocalDate date) {
        if (currency.equals(PLN)) return Optional.of(BigDecimal.ONE);
        //The right rate may exist but not be loaded yet, so an older one would be a wrong answer
        if (completeUntil == null || completeUntil.isBefore(date.minusDays(1))) return Optional.empty();
        NavigableMap<LocalDate, BigDecimal> rates = byCurrency.get(currency);
        return rates == null ? Optional.empty() : Optional.ofNullable(rates.lowerEntry(date)).map(Map.Entry::getValue);
    }

    private Optional<BigDecimal> lastUntil(String currency, LocalDate date) {
        if (currency.equals(PLN)) return Optional.of(BigDecimal.ONE);
        NavigableMap<LocalDate, BigDecimal> rates = byCurrency.get(currency);
        return rates == null ? Optional.empty() : Optional.ofNullable(rates.floorEntry(date)).map(Map.Entry::getValue);
    }

    private Optional<BigDecimal> newest(String currency) {
        if (currency.equals(PLN)) return Optional.of(BigDecimal.ONE);
        NavigableMap<LocalDate, BigDecimal> rates = byCurrency.get(currency);
        return rates == null ? Optional.empty() : Optional.of(rates.lastEntry().getValue());
    }
}
