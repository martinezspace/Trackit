package com.trackit.priceworker;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDate;

/**
 * An instrument that investment-service needs prices of. Everything except the id and the date can be missing.
 * The symbol is what the provider called it last time.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PriceRequest(String instrumentId, String ticker, String isin, String currency,
                           String symbol, String symbolCurrency, LocalDate from) {}
