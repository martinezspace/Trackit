package com.trackit.investmentservice.bonds;

import java.math.BigDecimal;
import java.util.List;

//What one series pays. rates: for a whole year (0.0535 is 5.35%), one per period and only those known so far.
//The others are null when they don't apply: interest, in zł for one bond, is only given for three-month bonds.
public record BondSeries(String series, String isin, BigDecimal margin, BigDecimal interest, BigDecimal exchangePrice,
                         List<BigDecimal> rates) {}
