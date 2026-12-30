package com.trackit.investmentservice.service;

import com.trackit.investmentservice.csv.ParsedTransaction;
import com.trackit.investmentservice.model.BrokerFormat;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.Listing;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.investmentservice.repository.InstrumentRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@DataJpaTest
@Import(InstrumentMatcher.class)
class InstrumentMatcherTest {

    private static final BrokerFormat T212 = BrokerFormat.TRADING212_STANDARD;
    private static final BrokerFormat XTB = BrokerFormat.XTB_STANDARD;
    private static final BrokerFormat PPK = BrokerFormat.NATIONALE_NEDERLANDEN_PPK;

    @Autowired
    private InstrumentMatcher matcher;

    @Autowired
    private InstrumentRepository instrumentRepository;

    @Test
    void findOrCreate_returnsNull_whenRowHasNoInstrument() {
        assertThat(matcher.findOrCreate(row(TransactionType.DEPOSIT, null, null, null, null), T212)).isNull();
    }

    @Test
    void findOrCreate_addsListing_whenSameIsinTradesInAnotherCurrency() {
        Instrument first = matcher.findOrCreate(row(TransactionType.BUY, "IE00B5BMR087", "SXR8", "S&P 500", "EUR"), T212);
        Instrument second = matcher.findOrCreate(row(TransactionType.BUY, "IE00B5BMR087", "CSPX", "S&P 500", "USD"), T212);
        matcher.findOrCreate(row(TransactionType.SELL, "IE00B5BMR087", "CSPX", "S&P 500", "USD"), T212);
        instrumentRepository.flush();

        assertThat(second).isSameAs(first);
        assertThat(first.isConfirmed()).isTrue();
        assertThat(first.getListings())
                .extracting(Listing::getTicker, Listing::getCurrency, Listing::isPrimary)
                .containsExactly(tuple("SXR8", "EUR", true), tuple("CSPX", "USD", false));
    }

    @Test
    void findOrCreate_usesTheTypeFromTheFile_whenThereIsOne() {
        ParsedTransaction etf = row(TransactionType.BUY, null, "SXR8.DE", "S&P 500", "EUR").toBuilder()
                .instrumentType(InstrumentType.ETF).build();

        assertThat(matcher.findOrCreate(etf, XTB).getInstrumentType()).isEqualTo(InstrumentType.ETF);
    }

    @Test
    void findOrCreate_takesCurrencyFromTrade_notFromDividend() {
        Instrument instrument = matcher.findOrCreate(row(TransactionType.DIVIDEND, "IE00B3RBWM25", "VGWL", "FTSE", "USD"), T212);
        assertThat(instrument.getCurrency()).isNull();

        matcher.findOrCreate(row(TransactionType.BUY, "IE00B3RBWM25", "VGWL", "FTSE", "EUR"), T212);

        assertThat(instrument.getCurrency()).isEqualTo("EUR");
        assertThat(instrument.getListings()).hasSize(1);
    }

    @Test
    void findOrCreate_matchesByAlias_onlyWithinTheSameBroker() {
        Instrument xtb = matcher.findOrCreate(row(TransactionType.BUY, null, "CDR.PL", "CD Projekt", "PLN"), XTB);
        Instrument renamed = matcher.findOrCreate(row(TransactionType.BUY, null, "CDR.PL", "CD PROJEKT SA", "PLN"), XTB);
        Instrument otherBroker = matcher.findOrCreate(row(TransactionType.BUY, null, "CDR", "CD Projekt", "PLN"), T212);

        assertThat(renamed).isSameAs(xtb);
        assertThat(xtb.isConfirmed()).isFalse();
        assertThat(otherBroker).isNotSameAs(xtb);
    }

    @Test
    void findOrCreate_matchesATickerThatNamesItsMarket_acrossBrokers() {
        Instrument xtb = matcher.findOrCreate(row(TransactionType.BUY, null, "UBER.US", "Uber", "USD"), XTB);
        Instrument emakler = matcher.findOrCreate(
                row(TransactionType.BUY, "US90353T1007", "UBER.US", "UBER", "USD"), BrokerFormat.MBANK_STANDARD);
        //And the other way round
        Instrument xtbAgain = matcher.findOrCreate(row(TransactionType.BUY, null, "NOW.US", "ServiceNow", "USD"), XTB);
        Instrument first = matcher.findOrCreate(
                row(TransactionType.BUY, "US81762P1021", "NOW.US", "SERVICENOW", "USD"), BrokerFormat.MBANK_STANDARD);

        assertThat(emakler).isSameAs(xtb);
        //Shared by every user, so one file doesn't give it an ISIN
        assertThat(xtb.getIsin()).isNull();
        assertThat(xtbAgain).isSameAs(first);
    }

    @Test
    void findOrCreate_keepsSharesWithTheSameTickerApart_whenTheirIsinsDiffer() {
        Instrument one = matcher.findOrCreate(row(TransactionType.BUY, "US0000000001", "ABC.US", "One", "USD"), T212);
        Instrument other = matcher.findOrCreate(row(TransactionType.BUY, "US0000000002", "ABC.US", "Other", "USD"), T212);

        assertThat(other).isNotSameAs(one);
    }

    @Test
    void findOrCreateFor_keepsNamesOfAnUnknownBroker_toTheUserAndTheBroker() {
        InvestmentAccount mine = accountAt("My broker", UUID.randomUUID());
        Instrument bought = matcher.findOrCreateFor(mine, row(TransactionType.BUY, null, "ABC", "Alphabet Soup", "PLN"));
        Instrument dividend = matcher.findOrCreateFor(mine, row(TransactionType.DIVIDEND, null, null, "Alphabet Soup", null));
        Instrument sameBroker = matcher.findOrCreateFor(accountAt(" my BROKER", mine.getUserId()), row(TransactionType.SELL, null, "ABC", "ABC", "PLN"));

        assertThat(dividend).isEqualTo(bought);
        assertThat(sameBroker).isEqualTo(bought);
        assertThat(matcher.findOrCreateFor(accountAt("Another", mine.getUserId()), row(TransactionType.BUY, null, "ABC", "ABC", "PLN"))).isNotEqualTo(bought);
        assertThat(matcher.findOrCreateFor(accountAt("My broker", UUID.randomUUID()), row(TransactionType.BUY, null, "ABC", "ABC", "PLN"))).isNotEqualTo(bought);
        //Nor does it teach anyone else's files
        assertThat(matcher.findKnown(null, "ABC", XTB)).isEmpty();
    }

    private static InvestmentAccount accountAt(String broker, UUID userId) {
        InvestmentAccount account = new InvestmentAccount();
        account.setUserId(userId);
        account.setBrokerName(broker);
        return account;
    }

    @Test
    void findOrCreate_matchesFundsByName() {
        Instrument first = matcher.findOrCreate(row(TransactionType.BUY, null, null, "Nasze Jutro 2065", "PLN"), PPK);
        Instrument same = matcher.findOrCreate(row(TransactionType.BUY, null, null, "Nasze Jutro 2065", "PLN"), PPK);
        Instrument other = matcher.findOrCreate(row(TransactionType.BUY, null, null, "Nasze Jutro 2060", "PLN"), PPK);

        assertThat(first.getInstrumentType()).isEqualTo(InstrumentType.FUND);
        assertThat(same).isSameAs(first);
        assertThat(other).isNotSameAs(first);
    }

    @Test
    void findOrCreate_guessesTheCountry_onlyWhenTheFileSaysSomething() {
        assertThat(country("US0378331005", "AAPL", null)).isEqualTo("US");
        assertThat(country(null, "CDR.PL", null)).isEqualTo("PL");
        assertThat(country(null, "VOD.UK", null)).isEqualTo("GB");

        //Where a fund is registered or traded isn't where its money is
        assertThat(country("IE00B5BMR087", "SXR8", null)).isNull();
        assertThat(country(null, "SXR8.DE", InstrumentType.ETF)).isNull();
        assertThat(country(null, null, null)).isNull();
        assertThat(country("XS0000000001", "BOND", null)).isNull();
        assertThat(country(null, "ABC", null)).isNull();
    }

    private String country(String isin, String ticker, InstrumentType type) {
        return matcher.findOrCreate(row(TransactionType.BUY, isin, ticker, "Name of " + isin + ticker, "EUR").toBuilder()
                .instrumentType(type).build(), XTB).getCountry();
    }

    private ParsedTransaction row(TransactionType type, String isin, String ticker, String name, String priceCurrency) {
        return ParsedTransaction.builder()
                .transactionType(type).isin(isin).ticker(ticker).instrumentName(name).priceCurrency(priceCurrency)
                .build();
    }
}
