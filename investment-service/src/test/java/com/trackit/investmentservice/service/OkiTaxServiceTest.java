package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.OkiTaxResponseDTO;
import com.trackit.investmentservice.dto.OkiTaxResponseDTO.UndecidedResponseDTO;
import com.trackit.investmentservice.fx.FxRate;
import com.trackit.investmentservice.fx.FxRateService;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.mapper.HoldingMapper;
import com.trackit.investmentservice.model.AccountType;
import com.trackit.investmentservice.model.BrokerFormat;
import com.trackit.investmentservice.model.ImportBatch;
import com.trackit.investmentservice.model.ImportStatus;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.PriceHistory;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.investmentservice.model.UserInstrument;
import com.trackit.investmentservice.repository.ImportBatchRepository;
import com.trackit.investmentservice.repository.InstrumentRepository;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.repository.PriceHistoryRepository;
import com.trackit.investmentservice.repository.UserInstrumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static com.trackit.investmentservice.model.TransactionType.BUY;
import static com.trackit.investmentservice.model.TransactionType.DEPOSIT;
import static com.trackit.investmentservice.model.TransactionType.WITHDRAWAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import({PortfolioService.class, OkiTaxService.class, AccountHistoryLoader.class, AccountHistoryService.class,
        HoldingService.class, HoldingMapper.class})
class OkiTaxServiceTest {

    @TestConfiguration
    static class OnTenthOfJanuary {
        @Bean
        Clock clock() {
            return Clock.fixed(day(10).atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        }
    }

    @Autowired
    private PortfolioService portfolioService;
    @Autowired
    private HoldingService holdingService;
    @Autowired
    private InvestmentAccountRepository accountRepository;
    @Autowired
    private ImportBatchRepository importBatchRepository;
    @Autowired
    private InstrumentRepository instrumentRepository;
    @Autowired
    private InvestmentTransactionRepository transactionRepository;
    @Autowired
    private PriceHistoryRepository priceHistoryRepository;
    @Autowired
    private UserInstrumentRepository userInstrumentRepository;

    @MockitoBean
    private FxRateService fxRateService;

    private final UUID userId = UUID.randomUUID();
    private InvestmentAccount oki;

    @BeforeEach
    void setUp() {
        oki = account(AccountType.OKI, "PLN");
        when(fxRateService.load(any())).thenReturn(new FxRates(List.of(
                new FxRate("EUR", day(1).minusDays(1), new BigDecimal("4.00"))), day(31)));
    }

    @Test
    void estimate_taxesOnlyWhatIsAboveTheTaxFreeAmount_whenItIsInZloty() {
        money(oki, DEPOSIT, 1, "140000");

        OkiTaxResponseDTO result = estimate();

        assertThat(result.getTax()).isEqualTo("340.00");
        assertThat(result.getRatePct()).isEqualTo("0.85");
        assertThat(result.getAverageValue()).isEqualTo("140000.00");
        assertThat(result.getTaxFreeValue()).isEqualTo("140000.00");
        assertThat(result.getTaxFreeLimit()).isEqualTo("100000");
        assertThat(result.getUndecided()).isEmpty();
    }

    @Test
    void estimate_taxesForeignSharesFromTheFirstZloty_andPolishOnesNot() {
        Instrument foreign = instrument("Foreign", "US0378331005", InstrumentType.STOCK);
        Instrument polish = instrument("Polish", "PLOPTTC00011", InstrumentType.STOCK);
        money(oki, DEPOSIT, 1, "50000");
        buy(oki, foreign, 1, "10", "20000");
        buy(oki, polish, 1, "10", "30000");
        price(foreign, 1, "2000");
        price(polish, 1, "3000");

        OkiTaxResponseDTO result = estimate();

        assertThat(result.getTax()).isEqualTo("170.00");
        assertThat(result.getTaxFreeValue()).isEqualTo("30000.00");
    }

    @Test
    void estimate_hasALowerTaxFreeLimit_forTreasuryBonds() {
        Instrument bond = instrument("EDO0137", null, InstrumentType.TREASURY_BOND);
        money(oki, DEPOSIT, 1, "50000");
        buy(oki, bond, 1, "500", "50000");
        price(bond, 1, "100");

        OkiTaxResponseDTO result = estimate();

        //0.85% of the 25,000 above it
        assertThat(result.getTax()).isEqualTo("212.50");
        assertThat(result.getSavingsValue()).isEqualTo("50000.00");
        assertThat(result.getSavingsLimit()).isEqualTo("25000");
        assertThat(result.getTaxFreeValue()).isEqualTo("25000.00");
        assertThat(result.getUndecided()).isEmpty();
    }

    @Test
    void estimate_countsAFundAsTaxedAndAsksAboutIt_untilTheUserAnswers() {
        Instrument fund = instrument("Polish ETF", "PLBETFW00015", InstrumentType.ETF);
        money(oki, DEPOSIT, 1, "50000");
        buy(oki, fund, 1, "10", "50000");
        price(fund, 1, "5000");

        OkiTaxResponseDTO asked = estimate();
        assertThat(asked.getTax()).isEqualTo("425.00");
        assertThat(asked.getUndecided()).extracting(UndecidedResponseDTO::getName).containsExactly("Polish ETF");

        UserInstrument choice = new UserInstrument();
        choice.setUserId(userId);
        choice.setInstrument(fund);
        choice.setType(InstrumentType.ETF);
        choice.setOkiTaxFree(true);
        userInstrumentRepository.save(choice);

        OkiTaxResponseDTO answered = estimate();
        assertThat(answered.getTax()).isEqualTo("0.00");
        assertThat(answered.getUndecided()).isEmpty();
    }

    @Test
    void estimate_averagesOverTheDaysTheAccountExisted() {
        //200,000 on days 6 and 7, and 100,000 on days 8 to 10
        money(oki, DEPOSIT, 6, "200000");
        money(oki, WITHDRAWAL, 8, "100000");

        assertThat(estimate().getAverageValue()).isEqualTo("140000.00");
    }

    @Test
    void estimate_countsMoneyThatOnlyPassedThroughADay() {
        money(oki, DEPOSIT, 1, "100000");
        money(oki, DEPOSIT, 5, "50000");
        money(oki, WITHDRAWAL, 5, "50000");

        //50,000 more shared over ten days
        assertThat(estimate().getAverageValue()).isEqualTo("105000.00");
    }

    @Test
    void estimate_sharesOneTaxFreeAmountBetweenAllOkis_alsoWhenOneIsChosen() {
        InvestmentAccount second = account(AccountType.OKI, "PLN");
        money(oki, DEPOSIT, 1, "80000");
        money(second, DEPOSIT, 1, "60000");

        assertThat(estimate(List.of(second.getId()), null, "PLN").getTax()).isEqualTo("340.00");
    }

    @Test
    void estimate_taxesForeignMoney_andShowsTheTaxInTheMainCurrency() {
        InvestmentAccount euro = account(AccountType.OKI, "EUR");
        money(euro, DEPOSIT, 1, "10000");

        OkiTaxResponseDTO result = estimate(List.of(), null, "EUR");

        assertThat(result.getAverageValue()).isEqualTo("40000.00");
        assertThat(result.getTaxFreeValue()).isEqualTo("0.00");
        //340 zł
        assertThat(result.getTax()).isEqualTo("85.00");
    }

    @Test
    void estimate_isUnknown_whileAnImportIsRunning() {
        money(oki, DEPOSIT, 1, "140000");
        ImportBatch batch = new ImportBatch();
        batch.setAccount(oki);
        batch.setFilename("file.csv");
        batch.setBrokerFormat(BrokerFormat.XTB_STANDARD);
        batch.setStatus(ImportStatus.PROCESSING);
        importBatchRepository.save(batch);

        OkiTaxResponseDTO result = estimate();

        assertThat(result.getTax()).isNull();
        assertThat(result.getAverageValue()).isNull();
        assertThat(result.getTaxFreeValue()).isNull();
    }

    @Test
    void estimate_isMissing_withoutAnOki_andBeforeTheFirstYear() {
        InvestmentAccount regular = account(AccountType.BROKERAGE, "PLN");
        money(regular, DEPOSIT, 1, "1000");
        money(oki, DEPOSIT, 1, "1000");

        assertThat(estimate(List.of(regular.getId()), null, "PLN")).isNull();
        assertThat(estimate(List.of(), LocalDate.of(2026, 12, 31), "PLN")).isNull();
    }

    private OkiTaxResponseDTO estimate() {
        return estimate(List.of(), null, "PLN");
    }

    private OkiTaxResponseDTO estimate(List<UUID> accountIds, LocalDate to, String currency) {
        accountRepository.findByUserId(userId).forEach(account -> holdingService.recalculateHoldings(account.getId()));
        return portfolioService.getPortfolio(userId, accountIds, null, to, null, currency).getOki();
    }

    private static LocalDate day(int day) {
        return LocalDate.of(2027, 1, day);
    }

    private InvestmentAccount account(AccountType type, String currency) {
        InvestmentAccount account = new InvestmentAccount();
        account.setUserId(userId);
        account.setAccountType(type);
        account.setBrokerName("XTB");
        account.setCurrency(currency);
        return accountRepository.saveAndFlush(account);
    }

    private Instrument instrument(String name, String isin, InstrumentType type) {
        Instrument instrument = new Instrument();
        instrument.setName(name);
        instrument.setIsin(isin);
        instrument.setInstrumentType(type);
        instrument.addListing(name, null, "PLN");
        return instrumentRepository.save(instrument);
    }

    private void buy(InvestmentAccount account, Instrument instrument, int day, String quantity, String amount) {
        InvestmentTransaction trade = transaction(account, BUY, day, amount);
        trade.setInstrument(instrument);
        trade.setQuantity(new BigDecimal(quantity));
        trade.setPriceCurrency("PLN");
        transactionRepository.save(trade);
    }

    private void money(InvestmentAccount account, TransactionType type, int day, String amount) {
        transactionRepository.save(transaction(account, type, day, amount));
    }

    private static InvestmentTransaction transaction(InvestmentAccount account, TransactionType type, int day,
                                                     String amount) {
        InvestmentTransaction transaction = new InvestmentTransaction();
        transaction.setAccount(account);
        transaction.setTransactionType(type);
        transaction.setTransactionDate(day(day));
        transaction.setAmount(new BigDecimal(amount));
        transaction.setCurrency(account.getCurrency());
        return transaction;
    }

    private void price(Instrument instrument, int day, String amount) {
        PriceHistory price = new PriceHistory();
        price.setListing(instrument.getPrimaryListing());
        price.setPriceDate(day(day));
        price.setClosePrice(new BigDecimal(amount));
        price.setCurrency("PLN");
        priceHistoryRepository.save(price);
    }
}
