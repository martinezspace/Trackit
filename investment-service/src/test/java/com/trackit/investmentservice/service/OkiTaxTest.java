package com.trackit.investmentservice.service;

import com.trackit.investmentservice.service.OkiTax.Average;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class OkiTaxTest {

    private static final BigDecimal RATE = OkiTax.rate(2027);

    @Test
    void of_isZero_whenEverythingFitsInTheTaxFreeAmount() {
        assertThat(OkiTax.of(average("100000", "0"), RATE)).isEqualByComparingTo("0");
    }

    @Test
    void of_takesTheRateOfWhatIsAboveTheTaxFreeAmount() {
        assertThat(OkiTax.of(average("140000", "0"), RATE)).isEqualByComparingTo("340");
    }

    @Test
    void of_taxesForeignSharesFromTheFirstZloty() {
        //The tax-free amount isn't used for them, even when nothing else uses it
        assertThat(OkiTax.of(average("0", "120000"), RATE)).isEqualByComparingTo("1020");
        assertThat(OkiTax.of(average("50000", "10000"), RATE)).isEqualByComparingTo("85");
    }

    @Test
    void of_isUnknown_whenAnAmountOrTheRateIs() {
        assertThat(OkiTax.of(Average.UNKNOWN, RATE)).isNull();
        assertThat(OkiTax.of(average("0", "1000"), null)).isNull();
    }

    @Test
    void of_taxesSavingsAboveTheirOwnLimit() {
        //25,000 of the bonds is tax-free, and the rest isn't, although 60,000 of the whole limit is left
        assertThat(OkiTax.of(average("15000", "40000", "0"), RATE)).isEqualByComparingTo("127.50");
        assertThat(OkiTax.of(average("0", "25000", "0"), RATE)).isEqualByComparingTo("0");
        //Together they're above the limit of everything
        assertThat(OkiTax.of(average("90000", "20000", "0"), RATE)).isEqualByComparingTo("85");
    }

    private static Average average(String taxFree, String taxed) {
        return average(taxFree, "0", taxed);
    }

    private static Average average(String taxFree, String savings, String taxed) {
        return new Average(new BigDecimal(taxFree), new BigDecimal(savings), new BigDecimal(taxed));
    }
}
