package com.trackit.analyticsservice.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

// Something held now. The value is in the account's currency, and null when unknown.
public record Allocation(UUID accountId, UUID instrumentId, String instrumentName, String instrumentType,
                         String country, String currency, LocalDate priceDate, BigDecimal value) {

    public static final String CASH = "CASH";

    public static Allocation cash(UUID accountId, String currency, BigDecimal value) {
        return new Allocation(accountId, null, null, CASH, null, currency, null, value);
    }
}
