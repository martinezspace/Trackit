package com.trackit.investmentservice.prices;

import java.time.LocalDate;
import java.util.UUID;

//An instrument that needs prices, with everything the provider needs to find it
//symbol and symbolCurrency are null until the provider was asked about it once
public record PriceRequest(UUID instrumentId, String ticker, String isin, String currency,
                           String symbol, String symbolCurrency, LocalDate from) {}
