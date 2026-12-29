package com.trackit.investmentservice.bonds;

import com.trackit.investmentservice.dto.BondDetailsResponseDTO;
import com.trackit.investmentservice.dto.BondOfferResponseDTO;
import com.trackit.investmentservice.dto.BondPurchaseCreateDTO;
import com.trackit.investmentservice.dto.BondPurchaseResponseDTO;
import com.trackit.investmentservice.dto.BondRedemptionCreateDTO;
import com.trackit.investmentservice.dto.InstrumentPositionResponseDTO;
import com.trackit.investmentservice.dto.PortfolioResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.fx.FxRateService;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.mapper.HoldingMapper;
import com.trackit.investmentservice.model.AccountType;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.investmentservice.prices.PriceRequest;
import com.trackit.investmentservice.prices.PriceUpdateRepository;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.service.AccountHistoryService;
import com.trackit.investmentservice.service.HoldingService;
import com.trackit.investmentservice.service.ImportRates;
import com.trackit.investmentservice.service.InstrumentPositionService;
import com.trackit.investmentservice.service.PortfolioService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

//Bonds against a real database, and what the pages about investments then show. Today is 29 December 2026.
@DataJpaTest
@Import({BondService.class, BondLedger.class, BondRepository.class, PriceUpdateRepository.class, ImportRates.class,
        HoldingService.class, HoldingMapper.class, PortfolioService.class, InstrumentPositionService.class,
        AccountHistoryService.class, BondServiceTest.WithHiddenServices.class})
class BondServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 29);

    //These two are only seen in their own package
    @TestConfiguration
    @ComponentScan(basePackageClasses = PortfolioService.class, useDefaultFilters = false,
            includeFilters = @ComponentScan.Filter(type = FilterType.REGEX, pattern = ".*\\.(OkiTaxService|AccountHistoryLoader)"))
    static class WithHiddenServices {
        @Bean
        Clock clock() {
            return Clock.fixed(TODAY.atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        }
    }

    @Autowired private BondService bondService;
    @Autowired private BondLedger ledger;
    @Autowired private BondRepository bondRepository;
    @Autowired private PriceUpdateRepository priceUpdateRepository;
    @Autowired private EntityManager entityManager;
    @Autowired private PortfolioService portfolioService;
    @Autowired private InstrumentPositionService positionService;
    @Autowired private InvestmentAccountRepository accountRepository;
    @Autowired private InvestmentTransactionRepository transactionRepository;
    @MockitoBean private FxRateService fxRateService;

    private final UUID userId = UUID.randomUUID();
    private InvestmentAccount account;

    @BeforeEach
    void setUp() {
        when(fxRateService.load(any())).thenReturn(new FxRates(List.of(), TODAY));
        bondRepository.saveSeries(List.of(
                series("COI1229", "0.015", null, "0.05", "0.05"),
                series("OTS1226", null, "0.50", "0.02"),
                series("EDO0136", "0.02", null, "0.056"),
                series("EDO1236", "0.02", null, "0.0535")), "https://dane.test/december.xls");
        account = account(AccountType.BROKERAGE);
    }

    @Test
    void buy_addsTheInterestPaidSince_afterTax() {
        buy("COI1229", "2025-12-10", 10);

        assertThat(transactions()).extracting(InvestmentTransaction::getTransactionType, InvestmentTransaction::getTransactionDate,
                        each -> each.getAmount().doubleValue(), each -> each.getTax() == null ? 0 : each.getTax().doubleValue())
                .containsExactly(tuple(TransactionType.BUY, LocalDate.of(2025, 12, 10), 1000.0, 0.0),
                        tuple(TransactionType.INTEREST, LocalDate.of(2026, 12, 10), 40.5, 9.5));

        //19 of 365 days at 5%
        BondPurchaseResponseDTO purchase = purchases().getFirst();
        assertThat(purchase.getValue()).isEqualTo("1002.60");
        assertThat(purchase.getHeld()).isEqualTo(10);
        assertThat(purchase.getRatePct()).isEqualTo("5.00");
        assertThat(purchase.getMaturesOn()).isEqualTo("2029-12-10");
    }

    @Test
    void portfolio_countsBondsAndTheirInterest_withoutCashOrTaxToPay() {
        buy("COI1229", "2025-12-10", 10);

        PortfolioResponseDTO portfolio = portfolioService.getPortfolio(userId, List.of(), null, null, null, "PLN");

        assertThat(portfolio.getPerformance().getValue()).isEqualTo("1002.60");
        //40.50 of interest and 2.60 earned since
        assertThat(portfolio.getPerformance().getEarned()).isEqualTo("43.10");
        assertThat(portfolio.getCash()).isEqualTo("0.00");
        assertThat(portfolio.getTaxToPay()).isEqualTo("0.00");
        assertThat(portfolio.getKinds()).singleElement()
                .satisfies(kind -> assertThat(kind.getInstrumentType()).isEqualTo("TREASURY_BOND"));
    }

    @Test
    void buy_paysThemBack_whenTheyWereDue() {
        buy("OTS1226", "2026-09-10", 10);

        InvestmentTransaction end = transactions().getLast();
        assertThat(end.getTransactionType()).isEqualTo(TransactionType.SELL);
        assertThat(end.getTransactionDate()).isEqualTo("2026-12-10");
        assertThat(end.getAmount()).isEqualByComparingTo("1004.05");
        assertThat(end.getTax()).isEqualByComparingTo("0.95");
        assertThat(purchases().getFirst().getHeld()).isZero();
        assertThat(portfolioService.getPortfolio(userId, List.of(), null, null, null, "PLN").getTaxToPay())
                .as("the tax was taken already").isEqualTo("0.00");
    }

    @Test
    void buy_takesNoTax_onAnIke() {
        account = account(AccountType.IKE);
        buy("COI1229", "2025-12-10", 10);

        assertThat(transactions().getLast().getAmount()).isEqualByComparingTo("50");
        assertThat(transactions().getLast().getTax()).isNull();
    }

    @Test
    void redeem_takesTheFeeAndThenTheTax_ofTheChosenBonds() {
        buy("EDO0136", "2026-01-02", 10);
        redeem("2026-12-18", 4);

        //350 of 365 days at 5.6%: 105.37, less 3.00, of which 2.37 is income
        InvestmentTransaction sale = transactions().getLast();
        assertThat(sale.getPrice()).isEqualByComparingTo("105.37");
        assertThat(sale.getFee()).isEqualByComparingTo("12.00");
        assertThat(sale.getTax()).isEqualByComparingTo("1.81");
        assertThat(sale.getAmount()).isEqualByComparingTo("407.67");
        assertThat(purchases().getFirst().getHeld()).isEqualTo(6);
        assertThatThrownBy(() -> redeem("2026-12-18", 7)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void redeem_lowersTheInterestThatCameLater() {
        buy("COI1229", "2025-12-10", 10);
        redeem("2026-06-10", 6);

        List<InvestmentTransaction> interest = transactions().stream()
                .filter(each -> each.getTransactionType() == TransactionType.INTEREST).toList();
        assertThat(interest).singleElement()
                .satisfies(each -> assertThat(each.getAmount()).isEqualByComparingTo("16.20"));
    }

    @Test
    void redeem_isRefused_whenTheBondsWereDueByThen() {
        buy("OTS1226", "2026-09-10", 10);

        assertThatThrownBy(() -> redeem("2026-12-10", 1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void remove_takesEverythingWithIt() {
        buy("COI1229", "2025-12-10", 10);
        buy("COI1229", "2025-12-10", 2);
        redeem("2026-06-10", 1);

        bondService.remove(userId, UUID.fromString(purchases().getFirst().getId()));

        assertThat(purchases()).hasSize(1);
        assertThat(transactions()).extracting(InvestmentTransaction::getTransactionType)
                .containsExactly(TransactionType.BUY, TransactionType.INTEREST);
    }

    @Test
    void settle_changesNothing_whenDoneAgain() {
        buy("COI1229", "2025-12-10", 10);
        buy("OTS1226", "2026-09-10", 10);
        List<UUID> before = transactions().stream().map(InvestmentTransaction::getId).toList();

        ledger.settle(account.getId(), false);
        ledger.settle(account.getId(), true);

        assertThat(transactions()).extracting(InvestmentTransaction::getId).containsExactlyElementsOf(before);
        assertThat(bondRepository.findAccounts()).contains(account.getId());
    }

    @Test
    void settle_correctsInterest_whenTheMinistryCorrectsARate() {
        buy("COI1229", "2025-12-10", 10);

        bondRepository.saveSeries(List.of(series("COI1229", "0.015", null, "0.06", "0.05")), "https://dane.test/january.xls");
        ledger.settle(account.getId(), true);

        assertThat(transactions().getLast().getAmount()).isEqualByComparingTo("48.60");
        assertThat(bondRepository.isLoaded("https://dane.test/january.xls")).isTrue();
    }

    @Test
    void position_saysWhatTheyPay_andWhatTheyWouldBringToday() {
        buy("EDO0136", "2026-01-02", 10);

        InstrumentPositionResponseDTO position = position();

        BondDetailsResponseDTO bond = position.getBond();
        assertThat(position.getName()).isEqualTo("EDO0136 (2.01.2026)");
        assertThat(position.isConfirmed()).isTrue();
        assertThat(bond.getKind()).isEqualTo("EDO");
        assertThat(bond.getRatePct()).isEqualTo("5.60");
        assertThat(bond.getRateUntil()).isEqualTo("2027-01-02");
        assertThat(bond.getMarginPct()).isEqualTo("2.00");
        //361 days: 105.54, less 3.00, and 19% of 25.40
        assertThat(bond.getFeeIfRedeemed()).isEqualTo("30.00");
        assertThat(bond.getTaxIfRedeemed()).isEqualTo("4.83");
        assertThat(bond.getAmountIfRedeemed()).isEqualTo("1020.57");
    }

    @Test
    void position_leavesOutTheAmounts_whileBondsCannotBeGivenBack() {
        buy("EDO1236", "2026-12-28", 10);

        assertThat(position().getBond().getAmountIfRedeemed()).isNull();
        assertThat(position().getBond().getRatePct()).isEqualTo("5.35");
    }

    @Test
    void buy_countsWhatAnExchangeCost() {
        BondPurchaseCreateDTO request = request("EDO1236", "2026-12-20", 10);
        request.setExchanged(true);
        bondService.buy(userId, request);

        assertThat(transactions().getFirst().getAmount()).isEqualByComparingTo("999");
    }

    @Test
    void buy_isRefused_whenTheSeriesWasNotSoldThatDay_orTheAccountIsForSomethingElse() {
        assertThatThrownBy(() -> buy("EDO1236", "2026-11-20", 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> buy("EDO1236", "2026-12-30", 1)).hasMessage("The day can't be in the future");
        assertThatThrownBy(() -> buy("EDO0130", "2020-01-10", 1))
                .hasMessage("TrackIt doesn't know which bonds were sold in that month");

        account.setBrokerName("XTB");
        accountRepository.saveAndFlush(account);
        assertThatThrownBy(() -> buy("EDO1236", "2026-12-20", 1))
                .hasMessage("Bonds can only be added to an account for treasury bonds");
    }

    @Test
    void bonds_areNotFound_bySomeoneElse() {
        buy("EDO1236", "2026-12-20", 1);
        UUID other = UUID.randomUUID();
        UUID purchase = UUID.fromString(purchases().getFirst().getId());

        assertThatThrownBy(() -> bondService.getPurchases(other, account.getId())).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> bondService.remove(other, purchase)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> bondService.buy(other, request("EDO1236", "2026-12-20", 1)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getOffer_hasOnlyWhatWasSold_onceTheMinistryPublishedTheMonth() {
        List<BondOfferResponseDTO> offer = bondService.getOffer(LocalDate.of(2026, 12, 20));

        assertThat(offer).singleElement().satisfies(edo -> {
            assertThat(edo.getSeries()).isEqualTo("EDO1236");
            assertThat(edo.getRatePct()).isEqualTo("5.35");
            assertThat(edo.getExchangePrice()).isEqualTo("99.90");
        });
    }

    @Test
    void getOffer_hasEveryKindWithoutRates_beforeThat() {
        assertThat(bondService.getOffer(LocalDate.of(2026, 11, 20))).hasSize(BondKind.values().length)
                .allSatisfy(each -> assertThat(each.getRatePct()).isNull());
    }

    @Test
    void buy_countsAsWhatWasPaid_untilTheRateIsKnown() {
        buy("EDO1136", "2026-11-20", 10);
        assertThat(purchases().getFirst().getValue()).isEqualTo("1000.00");
        assertThat(purchases().getFirst().getRatePct()).isNull();
        assertThat(portfolioService.getPortfolio(userId, List.of(), null, null, null, "PLN").getPerformance().getValue())
                .isEqualTo("1000.00");

        bondRepository.saveSeries(List.of(series("EDO1136", "0.02", null, "0.0535")), "https://dane.test/january.xls");
        ledger.settle(account.getId(), true);
        assertThat(purchases().getFirst().getValue()).isEqualTo("1005.70");
    }

    @Test
    void findDue_leavesOutBonds_becauseNoProviderHasTheirPrices() {
        buy("EDO1236", "2026-12-20", 1);
        Instrument share = new Instrument();
        share.setName("Share");
        share.setInstrumentType(InstrumentType.STOCK);
        share.addListing("ABC", null, "PLN");
        entityManager.persist(share);
        InvestmentTransaction trade = new InvestmentTransaction();
        trade.setAccount(account(AccountType.BROKERAGE));
        trade.setInstrument(share);
        trade.setTransactionType(TransactionType.BUY);
        trade.setTransactionDate(TODAY);
        trade.setQuantity(BigDecimal.ONE);
        trade.setAmount(BigDecimal.TEN);
        trade.setCurrency("PLN");
        transactionRepository.saveAndFlush(trade);

        List<UUID> bonds = transactions().stream().map(each -> each.getInstrument().getId()).toList();
        assertThat(priceUpdateRepository.findDue("EODHD", Instant.now(), Instant.now()))
                .extracting(PriceRequest::instrumentId).contains(share.getId()).doesNotContainAnyElementsOf(bonds);
    }

    //Helpers

    private void buy(String series, String date, int quantity) {
        bondService.buy(userId, request(series, date, quantity));
    }

    private BondPurchaseCreateDTO request(String series, String date, int quantity) {
        BondPurchaseCreateDTO request = new BondPurchaseCreateDTO();
        request.setAccountId(account.getId());
        request.setSeries(series);
        request.setBoughtOn(LocalDate.parse(date));
        request.setQuantity(quantity);
        return request;
    }

    //Of the newest purchase
    private void redeem(String date, int quantity) {
        BondRedemptionCreateDTO request = new BondRedemptionCreateDTO();
        request.setDate(LocalDate.parse(date));
        request.setQuantity(quantity);
        bondService.redeem(userId, UUID.fromString(purchases().getFirst().getId()), request);
    }

    private List<BondPurchaseResponseDTO> purchases() {
        return bondService.getPurchases(userId, account.getId());
    }

    private InstrumentPositionResponseDTO position() {
        return positionService.getPosition(userId, UUID.fromString(purchases().getFirst().getInstrumentId()), List.of(), null, null, "PLN");
    }

    private List<InvestmentTransaction> transactions() {
        return transactionRepository.findByAccount_IdAndCancelledAtIsNull(account.getId()).stream()
                .sorted(Comparator.comparing(InvestmentTransaction::getTransactionDate)).toList();
    }

    private InvestmentAccount account(AccountType type) {
        InvestmentAccount created = new InvestmentAccount();
        created.setUserId(userId);
        created.setAccountType(type);
        created.setBrokerName(InvestmentAccount.BONDS);
        created.setCurrency("PLN");
        return accountRepository.save(created);
    }

    private static BondSeries series(String code, String margin, String interest, String... rates) {
        return new BondSeries(code, "PL0000119731", margin == null ? null : new BigDecimal(margin),
                interest == null ? null : new BigDecimal(interest), new BigDecimal("99.90"),
                Arrays.stream(rates).map(BigDecimal::new).toList());
    }
}
