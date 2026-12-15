package com.trackit.investmentservice.model;

import java.math.BigDecimal;
import java.time.LocalDate;

//What one share cost on a day, counted in today's shares even if it was split since
public record InstrumentPrice(LocalDate date, BigDecimal amount, String currency, Source source) {

    //TRADE: what was paid in the account's own last trade, used while there is no newer market price
    public enum Source { MARKET, TRADE }
}
