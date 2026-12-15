package com.trackit.analyticsservice.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

// Rates for one calculation. Everything goes through PLN, because NBP only publishes rates to PLN.
public class FxRates {

    public static final String PLN = "PLN";

    private static final int RATE_SCALE = 12;

    private final Map<String, NavigableMap<LocalDate, BigDecimal>> byCurrency = new HashMap<>();

    public FxRates(Collection<FxRate> rates) {
        rates.forEach(rate -> byCurrency
                .computeIfAbsent(rate.currency(), currency -> new TreeMap<>())
                .put(rate.date(), rate.plnRate()));
    }

    // With the last rate published by the end of that day. Null when there is none.
    public BigDecimal convert(BigDecimal amount, String from, String to, LocalDate date) {
        if (from.equals(to)) return amount;
        BigDecimal fromRate = plnRate(from, date);
        BigDecimal toRate = plnRate(to, date);
        if (fromRate == null || toRate == null) return null;
        return amount.multiply(fromRate).divide(toRate, RATE_SCALE, RoundingMode.HALF_UP);
    }

    private BigDecimal plnRate(String currency, LocalDate date) {
        if (currency.equals(PLN)) return BigDecimal.ONE;
        NavigableMap<LocalDate, BigDecimal> rates = byCurrency.get(currency);
        Map.Entry<LocalDate, BigDecimal> rate = rates == null ? null : rates.floorEntry(date);
        return rate == null ? null : rate.getValue();
    }
}
