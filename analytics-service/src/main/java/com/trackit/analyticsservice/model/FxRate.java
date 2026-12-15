package com.trackit.analyticsservice.model;

import java.math.BigDecimal;
import java.time.LocalDate;

// How many PLN one unit of the currency cost that day
public record FxRate(String currency, LocalDate date, BigDecimal plnRate) {}
