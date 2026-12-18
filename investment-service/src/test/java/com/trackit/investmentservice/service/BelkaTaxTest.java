package com.trackit.investmentservice.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class BelkaTaxTest {

    @Test
    void of_takesNineteenPercentOfSalesAndDividends() {
        assertThat(BelkaTax.of(amount("1000"), amount("100"), BigDecimal.ZERO)).isEqualTo(amount("209.00"));
    }

    @Test
    void of_countsTaxTakenAbroad_whenItIsLessThanNineteenPercent() {
        //15 of 100 was taken in America, so 4 is left
        assertThat(BelkaTax.of(BigDecimal.ZERO, amount("85"), amount("15"))).isEqualTo(amount("4.00"));
    }

    @Test
    void of_addsNothing_whenMoreWasTakenAbroad() {
        assertThat(BelkaTax.of(BigDecimal.ZERO, amount("70"), amount("30"))).isEqualTo(amount("0.00"));
    }

    @Test
    void of_isZero_whenSalesLostMoney() {
        assertThat(BelkaTax.of(amount("-500"), BigDecimal.ZERO, BigDecimal.ZERO)).isEqualTo(amount("0.00"));
    }

    @Test
    void of_isUnknown_whenAnAmountIs() {
        assertThat(BelkaTax.of(null, BigDecimal.ZERO, BigDecimal.ZERO)).isNull();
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
