package com.trackit.investmentservice.model;


import java.math.BigDecimal;
import java.util.UUID;

//What an account holds of one instrument right now. Worked out on request, never stored.
//Null amounts are unknown, because a price or an exchange rate is missing.
public record Holding(
        UUID accountId,
        Instrument instrument,
        InstrumentDetails details,
        BigDecimal quantity,
        //Sold without a known purchase, so the import doesn't reach back far enough
        BigDecimal missingQuantity,
        //Null when there is none
        InstrumentPrice price,
        Amounts inAccountCurrency,
        Amounts inPln) {

    //Realized leaves out sales without a known purchase
    public record Amounts(String currency, BigDecimal invested, BigDecimal value, BigDecimal realizedProfit) {

        public BigDecimal unrealizedProfit() {
            return invested == null || value == null ? null : value.subtract(invested);
        }
    }
}
