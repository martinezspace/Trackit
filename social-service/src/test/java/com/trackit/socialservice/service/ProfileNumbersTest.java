package com.trackit.socialservice.service;

import com.trackit.socialservice.dto.HoldingShareResponseDTO;
import com.trackit.socialservice.dto.client.BankBalancesDTO;
import com.trackit.socialservice.dto.client.BankSummaryDTO;
import com.trackit.socialservice.dto.client.PortfolioDTO;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ProfileNumbersTest {

    static final LocalDate START = LocalDate.of(2026, 1, 1);
    static final LocalDate END = LocalDate.of(2026, 12, 20);

    static PortfolioDTO portfolio(String value, String putIn, String earned, List<PortfolioDTO.Holding> holdings) {
        return new PortfolioDTO(performance(value, putIn, earned),
                List.of(new PortfolioDTO.Day(START, null, null), new PortfolioDTO.Day(END, null, null)),
                List.of(new PortfolioDTO.Account(UUID.randomUUID(), performance(value, putIn, earned), holdings, null)));
    }

    static PortfolioDTO.PerformanceDTO performance(String value, String putIn, String earned) {
        return new PortfolioDTO.PerformanceDTO(decimal(value), decimal(putIn), decimal(earned), "8.00", "6.50",
                "7.10", "5.90", 400L);
    }

    static PortfolioDTO.Holding holding(String id, String name, String value) {
        return new PortfolioDTO.Holding(id, name, name.substring(0, 3).toUpperCase(), performance(value, null, null));
    }

    static BankBalancesDTO balances(String start, String end) {
        return new BankBalancesDTO(List.of(new BankBalancesDTO.Day(START, decimal(start)),
                new BankBalancesDTO.Day(END, decimal(end))), List.of());
    }

    static BankSummaryDTO summary(BankSummaryDTO.Flow... flows) {
        return new BankSummaryDTO(List.of(new BankSummaryDTO.Account("a1")), List.of(flows));
    }

    static BankSummaryDTO.Flow flow(String kind, String direction, String amount) {
        return new BankSummaryDTO.Flow(kind, direction, decimal(amount), null, 1);
    }

    private static BigDecimal decimal(String value) {
        return value == null ? null : new BigDecimal(value);
    }

    @Test
    void savings_isIncomeLessSpending_leavingOutTransfersAndInvesting() {
        ProfileNumbers.Savings savings = ProfileNumbers.savings(summary(flow("INCOME", "INBOUND", "10000"),
                flow("SPENDING", "OUTBOUND", "7500"), flow("TRANSFER", "OUTBOUND", "3000"),
                flow("INVESTING", "OUTBOUND", "1000")));

        assertThat(savings.saved()).isEqualByComparingTo("2500");
        assertThat(savings.rate()).isEqualByComparingTo("0.25");
    }

    @Test
    void savings_isUnknown_whenAnAmountIsOrThereAreNoBankAccounts() {
        assertThat(ProfileNumbers.savings(summary(flow("INCOME", "INBOUND", null))))
                .isEqualTo(ProfileNumbers.Savings.UNKNOWN);
        assertThat(ProfileNumbers.savings(new BankSummaryDTO(List.of(), List.of())))
                .isEqualTo(ProfileNumbers.Savings.UNKNOWN);
    }

    @Test
    void savings_hasNoRate_withoutIncome() {
        ProfileNumbers.Savings savings = ProfileNumbers.savings(summary(flow("SPENDING", "OUTBOUND", "200")));

        assertThat(savings.saved()).isEqualByComparingTo("-200");
        assertThat(savings.rate()).isNull();
    }

    @Test
    void netWorth_addsTheBanksOnTheLastDay_andGrowthCountsTheirChangeAsPutIn() {
        //Investments: 10,000 at the start, 1,000 put in and 1,000 earned. Banks: 5,000 to 6,000.
        ProfileNumbers.NetWorth netWorth = ProfileNumbers.netWorth(portfolio("12000", "1000", "1000", List.of()),
                balances("5000", "6000"));

        assertThat(netWorth.value()).isEqualByComparingTo("18000");
        //From 15,000 to 18,000
        assertThat(netWorth.growthPct()).isEqualByComparingTo("20");
    }

    @Test
    void netWorth_hasNoGrowth_whenMoreWasPutInThanThereWasAtTheStart() {
        ProfileNumbers.NetWorth netWorth = ProfileNumbers.netWorth(portfolio("12000", "11000", "0", List.of()),
                new BankBalancesDTO(List.of(), List.of()));

        assertThat(netWorth.value()).isEqualByComparingTo("12000");
        assertThat(netWorth.growthPct()).isNull();
    }

    @Test
    void netWorth_isUnknown_whenABalanceIsOrABankCouldNotBeRead() {
        assertThat(ProfileNumbers.netWorth(portfolio("12000", "0", "0", List.of()), balances("5000", null)).value())
                .isNull();
        assertThat(ProfileNumbers.netWorth(portfolio("12000", "0", "0", List.of()), null))
                .isEqualTo(ProfileNumbers.NetWorth.UNKNOWN);
    }

    @Test
    void holdings_areSharesOfTheWhole_withTheSameInstrumentTogether_andTheCash_biggestFirst() {
        PortfolioDTO portfolio = new PortfolioDTO(performance("5000", "0", "0"), List.of(), List.of(
                new PortfolioDTO.Account(UUID.randomUUID(), performance("2000", "0", "0"),
                        List.of(holding("i2", "Vanguard", "1000"), holding("i1", "Apple", "1000")),
                        new BigDecimal("600")),
                new PortfolioDTO.Account(UUID.randomUUID(), performance("3000", "0", "0"),
                        List.of(holding("i1", "Apple", "2000"), holding("i3", "Unknown", null)),
                        new BigDecimal("400"))));

        assertThat(ProfileNumbers.holdings(portfolio.accounts())).containsExactly(
                new HoldingShareResponseDTO("i1", "Apple", "APP", "0.600"),
                new HoldingShareResponseDTO("i2", "Vanguard", "VAN", "0.200"),
                new HoldingShareResponseDTO(null, "", null, "0.200"));
    }

    @Test
    void holdings_areNone_whenNothingIsWorthAnything() {
        assertThat(ProfileNumbers.holdings(portfolio("0", "0", "0", List.of()).accounts())).isEmpty();
    }
}
