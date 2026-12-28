package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.DailyValueResponseDTO;
import com.trackit.investmentservice.dto.HoldingResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.fx.FxRate;
import com.trackit.investmentservice.fx.FxRateService;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.mapper.HoldingMapper;
import com.trackit.investmentservice.model.AccountType;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.PriceHistory;
import com.trackit.investmentservice.model.StockSplit;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.investmentservice.repository.InstrumentRepository;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.repository.PriceHistoryRepository;
import com.trackit.investmentservice.repository.StockSplitRepository;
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
import java.util.function.Function;

import static com.trackit.investmentservice.model.TransactionType.BUY;
import static com.trackit.investmentservice.model.TransactionType.DEPOSIT;
import static com.trackit.investmentservice.model.TransactionType.FEE;
import static com.trackit.investmentservice.model.TransactionType.SELL;
import static com.trackit.investmentservice.model.TransactionType.WITHDRAWAL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import({AccountHistoryService.class, HoldingService.class, HoldingMapper.class})
class AccountHistoryServiceTest {

    @TestConfiguration
    static class OnTenthOfJanuary {
        @Bean
        Clock clock() {
            return Clock.fixed(day(10).atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        }
    }

    @Autowired
    private AccountHistoryService accountHistoryService;
    @Autowired
    private HoldingService holdingService;
    @Autowired
    private InvestmentAccountRepository accountRepository;
    @Autowired
    private InstrumentRepository instrumentRepository;
    @Autowired
    private InvestmentTransactionRepository transactionRepository;
    @Autowired
    private PriceHistoryRepository priceHistoryRepository;
    @Autowired
    private StockSplitRepository stockSplitRepository;

    @MockitoBean
    private FxRateService fxRateService;

    private final UUID userId = UUID.randomUUID();
    private InvestmentAccount account;
    private Instrument share;

    @BeforeEach
    void setUp() {
        account = new InvestmentAccount();
        account.setUserId(userId);
        account.setAccountType(AccountType.BROKERAGE);
        account.setBrokerName("XTB");
        account.setCurrency("PLN");
        accountRepository.save(account);

        share = new Instrument();
        share.setName("Share");
        share.setInstrumentType(InstrumentType.STOCK);
        share.addListing("SHR", null, "PLN");
        instrumentRepository.save(share);
        rates();
    }

    @Test
    void getDailyValues_followsCashAndShares_everyDay() {
        money(DEPOSIT, 1, "1000");
        trade(BUY, 3, "10", "600");
        trade(SELL, 6, "4", "280");
        money(FEE, 6, "5");
        money(WITHDRAWAL, 8, "100");
        price(3, "60");
        price(5, "65");
        price(9, "70");

        List<DailyValueResponseDTO> days = history();

        assertThat(days).hasSize(10);
        assertThat(days.get(0).getDate()).isEqualTo("2026-01-01");
        assertThat(days.get(9).getDate()).isEqualTo("2026-01-10");
        assertThat(days).extracting(DailyValueResponseDTO::getCash).containsExactly(
                "1000.00", "1000.00", "400.00", "400.00", "400.00", "675.00", "675.00", "575.00", "575.00", "575.00");
        //The price of the 5th counts until the 9th
        assertThat(days).extracting(DailyValueResponseDTO::getSecurities).containsExactly(
                "0.00", "0.00", "600.00", "600.00", "650.00", "390.00", "390.00", "390.00", "420.00", "420.00");
        assertThat(days).extracting(DailyValueResponseDTO::getNetDeposits).containsExactly(
                "1000.00", "1000.00", "1000.00", "1000.00", "1000.00", "1000.00", "1000.00", "900.00", "900.00", "900.00");
        assertThat(days.get(9).getTotal()).isEqualTo("995.00");
        assertThat(days.get(7).getOldestPriceDate()).isEqualTo("2026-01-05");
    }

    @Test
    void getDailyValues_agreesWithHoldingsToday() {
        account.setCurrency("USD");
        rates(rate("USD", 1, "4.00"), rate("USD", 9, "3.50"));
        money(DEPOSIT, 1, "5000");
        trade(BUY, 2, "10", "600");
        price(2, "240");
        split(5);
        trade(SELL, 7, "30", "200");

        HoldingResponseDTO holding = recalculated().get(0);

        assertThat(history().get(9).getSecurities()).isEqualTo(holding.getCurrentValue());
    }

    @Test
    void getDailyValues_doesNotJump_whenShareSplits() {
        money(DEPOSIT, 1, "1000");
        trade(BUY, 2, "10", "600");
        price(2, "60");
        split(5);
        trade(SELL, 7, "50", "300");
        price(8, "6.50");

        assertThat(values(DailyValueResponseDTO::getSecurities)).containsExactly(
                "0.00", "600.00", "600.00", "600.00", "600.00", "600.00", "300.00", "325.00", "325.00", "325.00");
    }

    @Test
    void getDailyValues_countsSharesSoldBeforeASplit() {
        money(DEPOSIT, 1, "1000");
        trade(BUY, 2, "10", "600");
        price(2, "60");
        trade(SELL, 3, "5", "300");
        split(5);

        assertThat(values(DailyValueResponseDTO::getSecurities)).containsExactly(
                "0.00", "600.00", "300.00", "300.00", "300.00", "300.00", "300.00", "300.00", "300.00", "300.00");
    }

    @Test
    void getDailyValues_convertsWithTheRateOfEachDay() {
        account.setCurrency("EUR");
        rates(rate("EUR", 1, "4.00"), rate("EUR", 5, "5.00"));
        money(DEPOSIT, 2, "1000");
        trade(BUY, 2, "10", "1000");
        price(2, "400");

        List<DailyValueResponseDTO> days = history();

        //4000 PLN
        assertThat(days.get(0).getSecurities()).isEqualTo("1000.00");
        assertThat(days.get(3).getDate()).isEqualTo("2026-01-05");
        assertThat(days.get(3).getSecurities()).isEqualTo("800.00");
    }

    //PPK files have no deposits, so without this the cash would go far below zero
    @Test
    void getDailyValues_countsPpkPaymentsAsDeposits() {
        account.setAccountType(AccountType.PPK);
        trade(BUY, 2, "10", "600").setPrice(new BigDecimal("60"));
        trade(BUY, 5, "10", "700").setPrice(new BigDecimal("70"));

        List<DailyValueResponseDTO> days = history();

        assertThat(days).allMatch(day -> day.getCash().equals("0.00"));
        assertThat(days.get(8).getNetDeposits()).isEqualTo("1300.00");
        //The unit price comes from the payments themselves
        assertThat(days.get(0).getTotal()).isEqualTo("600.00");
        assertThat(days.get(8).getTotal()).isEqualTo("1400.00");
    }

    //PKO gives no file with the money. A sale is then money taken out, and the next purchase brings it back.
    @Test
    void getDailyValues_countsTradesAsMoneyInAndOut_whenTheBrokerHasOnlyTrades() {
        account.setBrokerName("PKO");
        trade(BUY, 2, "10", "600");
        trade(SELL, 5, "4", "280");
        price(2, "60");

        List<DailyValueResponseDTO> days = history();

        assertThat(days).allMatch(day -> day.getCash().equals("0.00"));
        assertThat(days.get(0).getNetDeposits()).isEqualTo("600.00");
        assertThat(days.get(8).getNetDeposits()).isEqualTo("320.00");
        assertThat(days.get(8).getTotal()).isEqualTo("360.00");
    }

    @Test
    void getDailyValues_leavesCashUnknown_whenOlderTransactionsAreMissing() {
        trade(BUY, 2, "10", "600");
        money(DEPOSIT, 5, "5000");
        price(2, "60");

        List<DailyValueResponseDTO> days = history();

        assertThat(days).allMatch(day -> day.getCash() == null && day.getTotal() == null && day.getNetDeposits() == null);
        assertThat(days.get(0).getSecurities()).isEqualTo("600.00");
    }

    @Test
    void getDailyValues_keepsCash_whenAnOrderCostALittleMoreThanThereWas() {
        money(DEPOSIT, 1, "570");
        trade(BUY, 2, "10", "600");
        money(FEE, 3, "5");
        money(DEPOSIT, 5, "100");
        price(2, "60");

        assertThat(values(DailyValueResponseDTO::getCash)).startsWith("570.00", "-30.00", "-35.00", "-35.00", "65.00");
    }

    @Test
    void getDailyValues_leavesCashUnknown_whenMoneyWasSpentBelowZero() {
        money(DEPOSIT, 1, "570");
        trade(BUY, 2, "10", "600");
        trade(BUY, 3, "10", "600");
        price(2, "60");

        assertThat(history()).allMatch(day -> day.getCash() == null);
    }

    @Test
    void getDailyValues_leavesValueUnknown_untilThereIsAPrice() {
        money(DEPOSIT, 1, "1000");
        trade(BUY, 2, "10", "600");
        price(4, "60");

        assertThat(values(DailyValueResponseDTO::getTotal)).startsWith("1000.00", null, null, "1000.00");
    }

    @Test
    void getDailyValues_returnsOnlyTheRequestedDays() {
        money(DEPOSIT, 1, "1000");

        assertThat(accountHistoryService.getDailyValues(account.getId(), userId, day(4), day(6)))
                .extracting(DailyValueResponseDTO::getDate)
                .containsExactly("2026-01-04", "2026-01-05", "2026-01-06");
    }

    @Test
    void getDailyValues_returnsNothing_whenThereAreNoTransactions() {
        assertThat(history()).isEmpty();
    }

    @Test
    void getDailyValues_throwsException_whenDatesAreReversed() {
        assertThatThrownBy(() -> accountHistoryService.getDailyValues(account.getId(), userId, day(6), day(4)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void getDailyValues_throwsException_whenAccountBelongsToSomeoneElse() {
        assertThatThrownBy(() -> accountHistoryService.getDailyValues(account.getId(), UUID.randomUUID(), null, null))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private List<DailyValueResponseDTO> history() {
        holdingService.recalculateHoldings(account.getId());
        return accountHistoryService.getDailyValues(account.getId(), userId, null, null);
    }

    private List<String> values(Function<DailyValueResponseDTO, String> value) {
        return history().stream().map(value).toList();
    }

    private List<HoldingResponseDTO> recalculated() {
        holdingService.recalculateHoldings(account.getId());
        return holdingService.getAllHoldingsForAccount(account.getId(), userId);
    }

    private static LocalDate day(int day) {
        return LocalDate.of(2026, 1, day);
    }

    private void rates(FxRate... rates) {
        when(fxRateService.load(any())).thenReturn(new FxRates(List.of(rates), day(31)));
    }

    private static FxRate rate(String currency, int day, String plnRate) {
        return new FxRate(currency, day(day), new BigDecimal(plnRate));
    }

    private void money(TransactionType type, int day, String amount) {
        InvestmentTransaction transaction = new InvestmentTransaction();
        transaction.setAccount(account);
        transaction.setTransactionType(type);
        transaction.setTransactionDate(day(day));
        transaction.setAmount(new BigDecimal(amount));
        transaction.setCurrency(account.getCurrency());
        transactionRepository.save(transaction);
    }

    private InvestmentTransaction trade(TransactionType type, int day, String quantity, String amount) {
        InvestmentTransaction transaction = new InvestmentTransaction();
        transaction.setAccount(account);
        transaction.setInstrument(share);
        transaction.setTransactionType(type);
        transaction.setTransactionDate(day(day));
        transaction.setQuantity(new BigDecimal(quantity));
        transaction.setPriceCurrency("PLN");
        transaction.setAmount(new BigDecimal(amount));
        transaction.setCurrency(account.getCurrency());
        return transactionRepository.save(transaction);
    }

    private void price(int day, String amount) {
        PriceHistory price = new PriceHistory();
        price.setListing(share.getPrimaryListing());
        price.setPriceDate(day(day));
        price.setClosePrice(new BigDecimal(amount));
        price.setCurrency("PLN");
        priceHistoryRepository.save(price);
    }

    //10-for-1
    private void split(int day) {
        StockSplit split = new StockSplit();
        split.setInstrument(share);
        split.setSplitDate(day(day));
        split.setSharesBefore(BigDecimal.ONE);
        split.setSharesAfter(BigDecimal.TEN);
        stockSplitRepository.save(split);
    }

    @Test
    void getDailyValues_stopsOnTheDayTheAccountWasClosed() {
        money(DEPOSIT, 1, "1000");
        account.setClosedAt(day(4).atTime(12, 0).toInstant(ZoneOffset.UTC));

        assertThat(values(DailyValueResponseDTO::getDate))
                .containsExactly("2026-01-01", "2026-01-02", "2026-01-03", "2026-01-04");
    }

    @Test
    void emptySince_isTheLastTransaction_onlyWhenNeitherSharesNorCashAreLeft() {
        money(DEPOSIT, 1, "1000");
        assertThat(accountHistoryService.emptySince(account)).isEmpty();

        trade(BUY, 2, "10", "1000");
        price(2, "100");
        holdingService.recalculateHoldings(account.getId());
        assertThat(accountHistoryService.emptySince(account)).isEmpty();

        trade(SELL, 3, "10", "1200");
        holdingService.recalculateHoldings(account.getId());
        assertThat(accountHistoryService.emptySince(account)).isEmpty();

        money(WITHDRAWAL, 5, "1200");
        assertThat(accountHistoryService.emptySince(account)).contains(day(5));
    }
}
