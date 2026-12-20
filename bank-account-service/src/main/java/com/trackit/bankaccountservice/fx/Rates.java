package com.trackit.bankaccountservice.fx;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;

//NBP rates: how many PLN one unit of a currency costs, by day
public class Rates {

    public static final String PLN = "PLN";

    private final Map<String, NavigableMap<LocalDate, BigDecimal>> byCurrency = new HashMap<>();

    public Rates(Collection<Rate> rates) {
        rates.forEach(rate -> byCurrency.computeIfAbsent(rate.currency(), currency -> new TreeMap<>())
                .put(rate.date(), rate.plnRate()));
    }

    public static Rates none() {
        return new Rates(List.of());
    }

    //With the last rate published by the end of that day, as for a day's spending. Empty when it isn't known.
    public Optional<BigDecimal> convertOn(BigDecimal amount, String from, String to, LocalDate date) {
        if (from.equals(to)) return Optional.of(amount);
        return convert(amount, until(from, date), until(to, date));
    }

    //With the newest rate there is, as for today's balance
    public Optional<BigDecimal> convertNow(BigDecimal amount, String from, String to) {
        if (from.equals(to)) return Optional.of(amount);
        return convert(amount, until(from, LocalDate.MAX), until(to, LocalDate.MAX));
    }

    private Optional<BigDecimal> until(String currency, LocalDate date) {
        if (currency.equals(PLN)) return Optional.of(BigDecimal.ONE);
        NavigableMap<LocalDate, BigDecimal> rates = byCurrency.get(currency);
        return rates == null ? Optional.empty() : Optional.ofNullable(rates.floorEntry(date)).map(Map.Entry::getValue);
    }

    private static Optional<BigDecimal> convert(BigDecimal amount, Optional<BigDecimal> from, Optional<BigDecimal> to) {
        if (from.isEmpty() || to.isEmpty()) return Optional.empty();
        return Optional.of(amount.multiply(from.get()).divide(to.get(), 12, RoundingMode.HALF_UP));
    }

    public record Rate(String currency, LocalDate date, BigDecimal plnRate) {}
}
