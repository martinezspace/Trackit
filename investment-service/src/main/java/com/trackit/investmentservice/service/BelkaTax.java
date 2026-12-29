package com.trackit.investmentservice.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

//An estimate of Belka tax: 19% of the profit from sales and of dividends, in PLN.
//Sales are added up over the whole year, so a loss on one lowers the tax on others.
//Tax already taken abroad counts towards it on dividends, but not beyond 19%. Null amounts are unknown.
//An OKI has its own tax instead (OkiTax).
//Losses from earlier years, which can lower it too, aren't known here.
final class BelkaTax {

    static final BigDecimal RATE = new BigDecimal("0.19");

    private BelkaTax() {
    }

    //saleProfit: of one year's sales. dividends: of one instrument, after the tax taken, which is taxTaken.
    static BigDecimal of(BigDecimal saleProfit, BigDecimal dividends, BigDecimal taxTaken) {
        return of(saleProfit, onDividends(dividends, taxTaken));
    }

    //onDividends: what onDividends gave for each instrument, added up
    static BigDecimal of(BigDecimal saleProfit, BigDecimal onDividends) {
        if (saleProfit == null || onDividends == null) return null;
        return saleProfit.max(BigDecimal.ZERO).multiply(RATE).add(onDividends).setScale(2, RoundingMode.HALF_UP);
    }

    //Per instrument, because what was taken abroad only counts against the dividends it was taken from
    static BigDecimal onDividends(BigDecimal dividends, BigDecimal taxTaken) {
        if (dividends == null || taxTaken == null) return null;
        return dividends.add(taxTaken).multiply(RATE).subtract(taxTaken).max(BigDecimal.ZERO);
    }

    //If everything was sold at today's price
    static BigDecimal ifSold(BigDecimal profit) {
        if (profit == null) return null;
        return profit.max(BigDecimal.ZERO).multiply(RATE).setScale(2, RoundingMode.HALF_UP);
    }
}
