package com.trackit.investmentservice.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class BelkaTaxTest {

    @Test
    void thisYear_takesNineteenPercentOfSalesAndDividends() {
        assertThat(BelkaTax.thisYear(amount("1000"), amount("100"), BigDecimal.ZERO)).isEqualTo(amount("209.00"));
    }

    @Test
    void thisYear_countsTaxTakenAbroad_whenItIsLessThanNineteenPercent() {
        //15 of 100 was taken in America, so 4 is left
        assertThat(BelkaTax.thisYear(BigDecimal.ZERO, amount("85"), amount("15"))).isEqualTo(amount("4.00"));
    }

    @Test
    void thisYear_addsNothing_whenMoreWasTakenAbroad() {
        assertThat(BelkaTax.thisYear(BigDecimal.ZERO, amount("70"), amount("30"))).isEqualTo(amount("0.00"));
    }

    @Test
    void thisYear_isZero_whenSalesLostMoney() {
        assertThat(BelkaTax.thisYear(amount("-500"), BigDecimal.ZERO, BigDecimal.ZERO)).isEqualTo(amount("0.00"));
    }

    @Test
    void thisYear_isUnknown_whenAnAmountIs() {
        assertThat(BelkaTax.thisYear(null, BigDecimal.ZERO, BigDecimal.ZERO)).isNull();
    }

    @Test
    void ifSold_isZero_whenItWouldBeSoldAtALoss() {
        assertThat(BelkaTax.ifSold(amount("-10"))).isEqualTo(amount("0.00"));
        assertThat(BelkaTax.ifSold(amount("200"))).isEqualTo(amount("38.00"));
    }

    private static BigDecimal amount(String text) {
        return new BigDecimal(text);
    }
}
