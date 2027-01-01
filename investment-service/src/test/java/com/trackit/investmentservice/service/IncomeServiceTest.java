package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.IncomeResponseDTO;
import com.trackit.investmentservice.dto.IncomeResponseDTO.MonthResponseDTO;
import com.trackit.investmentservice.dto.IncomeResponseDTO.PayerResponseDTO;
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
import com.trackit.investmentservice.repository.ImportBatchRepository;
import com.trackit.investmentservice.repository.InstrumentRepository;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.repository.PriceHistoryRepository;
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
import static com.trackit.investmentservice.model.TransactionType.DIVIDEND;
import static com.trackit.investmentservice.model.TransactionType.FEE;
import static com.trackit.investmentservice.model.TransactionType.INTEREST;
import static com.trackit.investmentservice.model.TransactionType.SELL;
import static com.trackit.investmentservice.model.TransactionType.TAX;
import static com.trackit.investmentservice.model.TransactionType.TRANSFER_OUT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import({IncomeService.class, AccountHistoryLoader.class, AccountHistoryService.class, HoldingService.class,
        HoldingMapper.class})
class IncomeServiceTest {

    @TestConfiguration
    static class OnTenthOfJuly {
        @Bean
        Clock clock() {
            return Clock.fixed(LocalDate.of(2026, 7, 10).atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        }
    }

    @Autowired
    private IncomeService incomeService;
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

    @MockitoBean
    private FxRateService fxRateService;

    private final UUID userId = UUID.randomUUID();
    private InvestmentAccount regular;
    private Instrument bank;
    private Instrument fund;

    @BeforeEach
    void setUp() {
        regular = account(AccountType.BROKERAGE, "PLN");
        bank = instrument("Bank", "BNK");
        fund = instrument("Fund", "FND");
        rates();
    }

    @Test
    void getIncome_addsDividendsByMonthAndByWhoPaidThem() {
        trade(regular, bank, BUY, "2025-03-03", "10", "1000");
        trade(regular, fund, BUY, "2025-03-03", "5", "500");
        price(bank, "2026-07-09", "120");
        payout(regular, bank, DIVIDEND, "2025-06-10", "7");
        payout(regular, bank, DIVIDEND, "2026-02-10", "10");
        payout(regular, bank, TAX, "2026-02-10", "1.90");
        payout(regular, bank, DIVIDEND, "2026-05-10", "20");
        payout(regular, fund, DIVIDEND, "2026-05-12", "4");

        IncomeResponseDTO result = income(2026);

        assertThat(result.getFirstYear()).isEqualTo(2025);
        assertThat(result.getDividends()).isEqualTo("32.10");
        assertThat(result.getMonths()).hasSize(12);
        assertThat(result.getMonths()).filteredOn(month -> !month.getDividends().equals("0.00"))
                .extracting(MonthResponseDTO::getMonth, MonthResponseDTO::getDividends)
                .containsExactly(tuple("2026-02", "8.10"), tuple("2026-05", "24.00"));
        //28.10 of the 1200 the bank's shares are worth. The fund has no price, so its share isn't known.
        assertThat(result.getPayers()).extracting(PayerResponseDTO::getName, PayerResponseDTO::getAmount,
                        PayerResponseDTO::getTimes, PayerResponseDTO::getQuantity, PayerResponseDTO::getValuePct)
                .containsExactly(tuple("Bank", "28.10", 2, "10", "2.34"), tuple("Fund", "4.00", 1, "5", null));
    }

    @Test
    void getIncome_showsWhatTheTaxIsWorkedOutFrom() {
        trade(regular, bank, BUY, "2026-01-05", "10", "1000");
        trade(regular, bank, SELL, "2026-02-05", "5", "700");
        trade(regular, bank, SELL, "2026-03-05", "5", "450");
        payout(regular, bank, DIVIDEND, "2026-01-20", "81");
        payout(regular, bank, TAX, "2026-01-20", "10");

        IncomeResponseDTO result = income(2026);

        assertThat(result.getSaleProfit()).isEqualTo("150.00");
        assertThat(result.getTax().getSaleGains()).isEqualTo("200.00");
        assertThat(result.getTax().getSaleLosses()).isEqualTo("-50.00");
        assertThat(result.getTax().getDividends()).isEqualTo("81.00");
        assertThat(result.getTax().getTaken()).isEqualTo("10.00");
        //19% of 150, and what's missing to 19% of 81
        assertThat(result.getTax().getToPay()).isEqualTo("33.89");
    }

    @Test
    void getIncome_countsOnlyAccountsTaxedEveryYearInTheTax() {
        InvestmentAccount ike = account(AccountType.IKE, "PLN");
        trade(ike, bank, BUY, "2026-01-05", "10", "1000");
        trade(ike, bank, SELL, "2026-02-05", "10", "1500");

        assertThat(income(2026).getSaleProfit()).isEqualTo("500.00");
        assertThat(income(2026).getTax().getToPay()).isEqualTo("0.00");
        assertThat(incomeService.getIncome(userId, List.of(ike.getId()), 2026, "PLN").getTax()).isNull();
    }

    @Test
    void getIncome_leavesOutSharesMovedToAnotherBroker() {
        trade(regular, bank, BUY, "2026-01-05", "10", "1000");
        trade(regular, bank, TRANSFER_OUT, "2026-02-05", "10", "1000");

        assertThat(income(2026).getSaleProfit()).isEqualTo("0.00");
    }

    @Test
    void getIncome_addsFeesAndInterestOnCash() {
        trade(regular, bank, BUY, "2026-01-05", "10", "1000").setFee(new BigDecimal("3"));
        payout(regular, null, FEE, "2026-02-05", "5");
        payout(regular, null, INTEREST, "2026-02-28", "1.20");

        IncomeResponseDTO result = income(2026);

        assertThat(result.getCosts()).isEqualTo("8.00");
        assertThat(result.getInterest()).isEqualTo("1.20");
        assertThat(result.getDividends()).isEqualTo("0.00");
    }

    @Test
    void getIncome_convertsAtTheRateOfEachDay_andTheTaxAtTodays() {
        rates(new FxRate("EUR", LocalDate.of(2026, 1, 1), new BigDecimal("4.00")),
                new FxRate("EUR", LocalDate.of(2026, 7, 1), new BigDecimal("5.00")));
        payout(regular, bank, DIVIDEND, "2026-02-10", "100");

        IncomeResponseDTO result = incomeService.getIncome(userId, null, 2026, "EUR");

        assertThat(result.getCurrency()).isEqualTo("EUR");
        assertThat(result.getDividends()).isEqualTo("25.00");
        assertThat(result.getTax().getToPay()).isEqualTo("3.80");
    }

    @Test
    void getIncome_isUnknown_whileAFileIsBeingImported() {
        trade(regular, bank, BUY, "2026-01-05", "10", "1000");
        payout(regular, bank, DIVIDEND, "2026-02-10", "100");
        ImportBatch batch = new ImportBatch();
        batch.setAccount(regular);
        batch.setBrokerFormat(BrokerFormat.XTB_STANDARD);
        batch.setFilename("file.xlsx");
        batch.setS3Key("key");
        batch.setStatus(ImportStatus.PROCESSING);
        importBatchRepository.save(batch);

        IncomeResponseDTO result = income(2026);

        assertThat(result.getDividends()).isNull();
        assertThat(result.getSaleProfit()).isNull();
        assertThat(result.getCosts()).isNull();
        assertThat(result.getTax().getToPay()).isNull();
    }

    @Test
    void getIncome_isOfThisYear_whenNoneIsChosen_andRefusesOneThatHasntBegun() {
        IncomeResponseDTO result = income(null);

        assertThat(result.getYear()).isEqualTo(2026);
        assertThat(result.getFirstYear()).isEqualTo(2026);
        assertThat(result.getDividends()).isEqualTo("0.00");
        assertThat(result.getPayers()).isEmpty();
        assertThatThrownBy(() -> income(2027)).isInstanceOf(IllegalArgumentException.class);
    }

    private IncomeResponseDTO income(Integer year) {
        accountRepository.findByUserId(userId).forEach(account -> holdingService.recalculateHoldings(account.getId()));
        return incomeService.getIncome(userId, null, year, "PLN");
    }

    private void rates(FxRate... rates) {
        when(fxRateService.load(any())).thenReturn(new FxRates(List.of(rates), LocalDate.of(2026, 7, 10)));
    }

    private InvestmentAccount account(AccountType type, String currency) {
        InvestmentAccount account = new InvestmentAccount();
        account.setUserId(userId);
        account.setAccountType(type);
        account.setBrokerName("XTB");
        account.setCurrency(currency);
        return accountRepository.saveAndFlush(account);
    }

    private Instrument instrument(String name, String ticker) {
        Instrument instrument = new Instrument();
        instrument.setName(name);
        instrument.setInstrumentType(InstrumentType.STOCK);
        instrument.addListing(ticker, null, "PLN");
        return instrumentRepository.save(instrument);
    }

    private InvestmentTransaction trade(InvestmentAccount account, Instrument instrument, TransactionType type,
                                        String date, String quantity, String amount) {
        InvestmentTransaction trade = payout(account, instrument, type, date, amount);
        trade.setQuantity(new BigDecimal(quantity));
        trade.setPriceCurrency("PLN");
        return trade;
    }

    private InvestmentTransaction payout(InvestmentAccount account, Instrument instrument, TransactionType type,
                                         String date, String amount) {
        InvestmentTransaction transaction = new InvestmentTransaction();
        transaction.setAccount(account);
        transaction.setInstrument(instrument);
        transaction.setTransactionType(type);
        transaction.setTransactionDate(LocalDate.parse(date));
        transaction.setAmount(new BigDecimal(amount));
        transaction.setCurrency(account.getCurrency());
        return transactionRepository.save(transaction);
    }

    private void price(Instrument instrument, String date, String amount) {
        PriceHistory price = new PriceHistory();
        price.setListing(instrument.getPrimaryListing());
        price.setPriceDate(LocalDate.parse(date));
        price.setClosePrice(new BigDecimal(amount));
        price.setCurrency("PLN");
        priceHistoryRepository.save(price);
    }
}
