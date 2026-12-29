package com.trackit.investmentservice.model;

import org.junit.jupiter.api.Test;

import static com.trackit.investmentservice.model.InstrumentType.ETF;
import static com.trackit.investmentservice.model.InstrumentType.STOCK;
import static org.assertj.core.api.Assertions.assertThat;

class InstrumentDetailsTest {

    @Test
    void okiTaxFree_goesByTheIsin_whenAShareHasOne() {
        assertThat(guess(STOCK, "PLOPTTC00011", null)).isTrue();
        //Listed in Warsaw, but registered in Luxembourg
        assertThat(guess(STOCK, "LU2237380790", "PL")).isFalse();
    }

    @Test
    void okiTaxFree_goesByTheCountry_whenAShareHasNoIsin() {
        assertThat(guess(STOCK, null, "PL")).isTrue();
        assertThat(guess(STOCK, null, "US")).isFalse();
        assertThat(guess(STOCK, null, null)).isNull();
    }

    @Test
    void okiTaxFree_isAQuestion_whenItIsAFund() {
        assertThat(guess(ETF, "PLBETFW00015", "PL")).isNull();
        assertThat(guess(ETF, "IE00B5BMR087", null)).isNull();
    }

    @Test
    void okiTaxFree_isTheUsersAnswer_whenThereIsOne() {
        UserInstrument choice = new UserInstrument();
        choice.setType(STOCK);
        choice.setOkiTaxFree(true);

        assertThat(InstrumentDetails.of(instrument(STOCK, "LU2237380790", null), choice).okiTaxFree()).isTrue();
    }

    @Test
    void okiTaxFree_isGuessedFromTheKindTheUserGave() {
        UserInstrument choice = new UserInstrument();
        choice.setType(ETF);

        assertThat(InstrumentDetails.of(instrument(STOCK, "PLBETFW00015", "PL"), choice).okiTaxFree()).isNull();
    }

    private static Boolean guess(InstrumentType type, String isin, String country) {
        return InstrumentDetails.of(instrument(type, isin, country), null).okiTaxFree();
    }

    private static Instrument instrument(InstrumentType type, String isin, String country) {
        Instrument instrument = new Instrument();
        instrument.setInstrumentType(type);
        instrument.setIsin(isin);
        instrument.setCountry(country);
        return instrument;
    }
}
