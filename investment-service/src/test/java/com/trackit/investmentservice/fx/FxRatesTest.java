package com.trackit.investmentservice.fx;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class FxRatesTest {

    private static final LocalDate FRIDAY = LocalDate.of(2026, 12, 11);
    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 14);

    private final FxRates rates = new FxRates(List.of(
            new FxRate("USD", FRIDAY, new BigDecimal("4.00")),
            new FxRate("EUR", FRIDAY, new BigDecimal("4.50")),
            new FxRate("USD", MONDAY, new BigDecimal("4.10"))), MONDAY);

    @Test
    void convertTrade_usesFridaysRate_forMonday() {
        assertThat(rates.convertTrade(BigDecimal.TEN, "USD", "PLN", MONDAY)).get()
                .satisfies(amount -> assertThat(amount).isEqualByComparingTo("40"));
    }

    @Test
    void convertTrade_goesThroughPln_betweenTwoForeignCurrencies() {
        assertThat(rates.convertTrade(new BigDecimal("9"), "USD", "EUR", MONDAY)).get()
                .satisfies(amount -> assertThat(amount).isEqualByComparingTo("8"));
    }

    @Test
    void convertTrade_returnsEmpty_whenNewerRatesMayBeMissing() {
        //Wednesday needs Tuesday's rate, and Monday's would be wrong
        assertThat(rates.convertTrade(BigDecimal.TEN, "USD", "PLN", MONDAY.plusDays(2))).isEmpty();
        assertThat(rates.convertTrade(BigDecimal.TEN, "USD", "PLN", MONDAY.plusDays(1))).isPresent();
    }

    @Test
    void convertTrade_returnsEmpty_whenCurrencyOrDateIsUnknown() {
        assertThat(rates.convertTrade(BigDecimal.TEN, "XXX", "PLN", MONDAY)).isEmpty();
        assertThat(rates.convertTrade(BigDecimal.TEN, "USD", "PLN", FRIDAY)).isEmpty();
    }

    @Test
    void convert_needsNoRate_whenCurrencyStaysTheSame() {
        assertThat(rates.convertTrade(BigDecimal.TEN, "XXX", "XXX", MONDAY)).contains(BigDecimal.TEN);
        assertThat(rates.convertNow(BigDecimal.TEN, "XXX", "XXX")).contains(BigDecimal.TEN);
    }

    @Test
    void convertNow_usesNewestRate() {
        assertThat(rates.convertNow(BigDecimal.TEN, "USD", "PLN")).get()
                .satisfies(amount -> assertThat(amount).isEqualByComparingTo("41"));
    }

    @Test
    void convertOn_usesTheRateOfThatDay_orTheLastOneBeforeIt() {
        assertThat(rates.convertOn(BigDecimal.TEN, "USD", "PLN", MONDAY.minusDays(1))).get()
                .satisfies(amount -> assertThat(amount).isEqualByComparingTo("40"));
        assertThat(rates.convertOn(BigDecimal.TEN, "USD", "PLN", MONDAY)).get()
                .satisfies(amount -> assertThat(amount).isEqualByComparingTo("41"));
        assertThat(rates.convertOn(BigDecimal.TEN, "USD", "PLN", FRIDAY.minusDays(1))).isEmpty();
    }
}
