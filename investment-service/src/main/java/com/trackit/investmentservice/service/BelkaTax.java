package com.trackit.investmentservice.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

//An estimate of Belka tax: 19% of the profit from sales and of dividends, in PLN.
//The real one is worked out for the whole year over every instrument, so a loss on one lowers the tax on others.
//Tax already taken abroad counts towards it on dividends, but not beyond 19%. Null amounts are unknown.
final class BelkaTax {

    static final BigDecimal RATE = new BigDecimal("0.19");

    private BelkaTax() {
    }

    //saleProfit: of this year's sales. dividends: after the tax taken, which is taxTaken.
    static BigDecimal thisYear(BigDecimal saleProfit, BigDecimal dividends, BigDecimal taxTaken) {
        if (saleProfit == null || dividends == null || taxTaken == null) return null;
        BigDecimal onSales = saleProfit.max(BigDecimal.ZERO).multiply(RATE);
        BigDecimal onDividends = dividends.add(taxTaken).multiply(RATE).subtract(taxTaken).max(BigDecimal.ZERO);
        return onSales.add(onDividends).setScale(2, RoundingMode.HALF_UP);
    }

    //If everything was sold at today's price
    static BigDecimal ifSold(BigDecimal profit) {
        if (profit == null) return null;
        return profit.max(BigDecimal.ZERO).multiply(RATE).setScale(2, RoundingMode.HALF_UP);
    }
}
