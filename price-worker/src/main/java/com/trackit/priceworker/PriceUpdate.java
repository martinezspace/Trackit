package com.trackit.priceworker;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** What the provider knows about one instrument, as investment-service expects it. The symbol is null when it's unknown. */
public record PriceUpdate(String instrumentId, String provider, String symbol, String symbolCurrency, String currency,
                          List<Price> prices, List<Split> splits) {

    public record Price(LocalDate date, BigDecimal close) {}

    /** Every sharesBefore old shares became sharesAfter new ones. */
    public record Split(LocalDate splitDate, BigDecimal sharesBefore, BigDecimal sharesAfter) {}
}
