package com.trackit.investmentservice.prices;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class LogoAddressTest {

    @ParameterizedTest
    @CsvSource({"NVDA.US, NVDA", "PKO.WAR, PKO.WA", "AMZ.XETRA, AMZ.DE", "BRK.B.US, BRK.B"})
    void of_translatesTheExchange(String symbol, String expected) {
        assertThat(LogoAddress.of(null, symbol)).get().asString().contains("/symbol/" + expected + "?");
    }

    @Test
    void of_isEmpty_whenNothingIdentifiesIt() {
        assertThat(LogoAddress.of(null, null)).isEmpty();
        assertThat(LogoAddress.of(null, "X.NOWHERE")).isEmpty();
    }
}
