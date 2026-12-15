package com.trackit.analyticsservice.service;

import com.trackit.analyticsservice.client.BankAccountServiceClient;
import com.trackit.analyticsservice.client.InvestmentServiceClient;
import com.trackit.analyticsservice.dto.client.bank.BankAccountDTO;
import com.trackit.analyticsservice.dto.client.bank.BankTransactionDTO;
import com.trackit.analyticsservice.dto.client.bank.DailyBalanceDTO;
import com.trackit.analyticsservice.dto.client.investment.DailyValueDTO;
import com.trackit.analyticsservice.dto.client.investment.FxRateDTO;
import com.trackit.analyticsservice.dto.client.investment.HoldingDTO;
import com.trackit.analyticsservice.dto.client.investment.InvestmentAccountDTO;
import com.trackit.analyticsservice.dto.client.investment.InvestmentFlowDTO;
import com.trackit.analyticsservice.exception.SourceUnavailableException;
import com.trackit.analyticsservice.model.Account;
import com.trackit.analyticsservice.model.AccountSummary;
import com.trackit.analyticsservice.model.Allocation;
import com.trackit.analyticsservice.model.CashflowEntry;
import com.trackit.analyticsservice.model.DailyValue;
import com.trackit.analyticsservice.repository.AccountRepository;
import com.trackit.analyticsservice.repository.AllocationRepository;
import com.trackit.analyticsservice.repository.CashflowRepository;
import com.trackit.analyticsservice.repository.DailyValueRepository;
import com.trackit.analyticsservice.repository.FxRateRepository;
import com.trackit.analyticsservice.repository.InvestmentFlowRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.ResourceAccessException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ChartTest
@Import(SyncService.class)
class SyncServiceTest {

    @Autowired
    private SyncService syncService;
    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private DailyValueRepository dailyValueRepository;
    @Autowired
    private CashflowRepository cashflowRepository;
    @Autowired
    private InvestmentFlowRepository investmentFlowRepository;
    @Autowired
    private AllocationRepository allocationRepository;
    @Autowired
    private FxRateRepository fxRateRepository;

    @MockitoBean
    private InvestmentServiceClient investmentClient;
    @MockitoBean
    private BankAccountServiceClient bankAccountClient;

    private final UUID userId = UUID.randomUUID();
    private final UUID investmentId = UUID.randomUUID();
    private final UUID bankId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        when(investmentClient.getInvestmentAccounts(userId)).thenReturn(List.of(investmentAccount(true)));
        when(investmentClient.getDailyValues(investmentId, userId))
                .thenReturn(List.of(value("2026-01-05", "100.00"), value("2026-01-06", null)));
        when(investmentClient.getFxRates(any())).thenReturn(List.of(rate("2026-01-02"), rate("2026-01-06")));
        when(bankAccountClient.getBankAccounts(userId)).thenReturn(List.of(bankAccount()));
        when(bankAccountClient.getDailyBalances(bankId, userId)).thenReturn(List.of(balance("2026-01-06", "-20.00")));
    }

    @Test
    void sync_copiesAccountsAndValues() {
        syncService.sync(userId);

        assertThat(accounts()).extracting(Account::id)
                .containsExactlyInAnyOrder(investmentId, bankId);
        assertThat(values()).containsExactlyInAnyOrder(
                new DailyValue(investmentId, LocalDate.of(2026, 1, 5), new BigDecimal("100.00")),
                new DailyValue(investmentId, LocalDate.of(2026, 1, 6), null),
                new DailyValue(bankId, LocalDate.of(2026, 1, 6), new BigDecimal("-20.00")));
    }

    @Test
    void sync_addsUpBankTransactions_perDayCategoryCurrencyAndDirection() {
        UUID food = UUID.randomUUID();
        when(bankAccountClient.getTransactions(bankId, userId)).thenReturn(List.of(
                transaction("2026-01-05", "OUTBOUND", "10.50", "PLN", food),
                transaction("2026-01-05", "OUTBOUND", "4.50", "PLN", food),
                transaction("2026-01-05", "OUTBOUND", "3.00", "EUR", food),
                transaction("2026-01-05", "OUTBOUND", "7.00", "PLN", null),
                transaction("2026-01-05", "INBOUND", "100.00", "PLN", null)));

        syncService.sync(userId);

        LocalDate day = LocalDate.of(2026, 1, 5);
        assertThat(cashflowRepository.find(List.of(bankId))).containsExactlyInAnyOrder(
                new CashflowEntry(bankId, day, false, food, "Food", "#FF0000", "PLN", new BigDecimal("15.00"), 2),
                new CashflowEntry(bankId, day, false, food, "Food", "#FF0000", "EUR", new BigDecimal("3.00"), 1),
                new CashflowEntry(bankId, day, false, null, null, null, "PLN", new BigDecimal("7.00"), 1),
                new CashflowEntry(bankId, day, true, null, null, null, "PLN", new BigDecimal("100.00"), 1));
    }

    @Test
    void sync_copiesFlows_andWhatIsHeldNow() {
        UUID shareId = UUID.randomUUID();
        InvestmentFlowDTO flow = new InvestmentFlowDTO();
        flow.setDate("2026-01-05");
        flow.setDeposits("100.00");
        when(investmentClient.getFlows(investmentId, userId)).thenReturn(List.of(flow));
        when(investmentClient.getHoldings(investmentId, userId)).thenReturn(List.of(
                holding(shareId, "2.5", "60.00"), holding(UUID.randomUUID(), "0", "0.00")));
        DailyValueDTO today = value("2026-01-06", "100.00");
        today.setCash("40.00");
        when(investmentClient.getDailyValues(investmentId, userId)).thenReturn(List.of(today));

        syncService.sync(userId);

        assertThat(investmentFlowRepository.find(List.of(investmentId))).singleElement().satisfies(saved -> {
            assertThat(saved.deposits()).isEqualByComparingTo("100");
            assertThat(saved.realizedProfit()).isNull();
        });
        //The share that was sold completely isn't held any more
        assertThat(allocationRepository.find(List.of(investmentId))).containsExactlyInAnyOrder(
                new Allocation(investmentId, shareId, "Share", "STOCK", null, "USD", LocalDate.of(2026, 1, 2),
                        new BigDecimal("60.00")),
                Allocation.cash(investmentId, "EUR", new BigDecimal("40.00")));
    }

    @Test
    void sync_leavesNoOldDaysBehind() {
        syncService.sync(userId);
        when(investmentClient.getDailyValues(investmentId, userId)).thenReturn(List.of(value("2026-01-06", "7.00")));

        syncService.sync(userId);

        assertThat(values()).filteredOn(value -> value.accountId().equals(investmentId))
                .containsExactly(new DailyValue(investmentId, LocalDate.of(2026, 1, 6), new BigDecimal("7.00")));
    }

    //N6: an outage used to be saved as a net worth of 0
    @Test
    void sync_keepsEarlierValues_whenAServiceIsDown() {
        syncService.sync(userId);
        List<DailyValue> before = values();
        when(investmentClient.getInvestmentAccounts(userId)).thenThrow(new ResourceAccessException("down"));
        when(bankAccountClient.getDailyBalances(bankId, userId)).thenThrow(new ResourceAccessException("down"));

        assertThatThrownBy(() -> syncService.sync(userId)).isInstanceOf(SourceUnavailableException.class)
                .hasMessageContaining("investments, bank accounts");

        assertThat(values()).containsExactlyInAnyOrderElementsOf(before);
        assertThat(accounts()).noneMatch(Account::closed);
    }

    @Test
    void sync_savesTheRest_whenOneServiceIsDown() {
        when(investmentClient.getInvestmentAccounts(userId)).thenThrow(new ResourceAccessException("down"));

        assertThatThrownBy(() -> syncService.sync(userId)).isInstanceOf(SourceUnavailableException.class);

        assertThat(values()).extracting(DailyValue::accountId).containsExactly(bankId);
    }

    @Test
    void sync_closesBankAccount_thatIsNoLongerReturned() {
        syncService.sync(userId);
        when(bankAccountClient.getBankAccounts(userId)).thenReturn(List.of());

        syncService.sync(userId);

        assertThat(accounts()).filteredOn(account -> account.id().equals(bankId))
                .singleElement().matches(Account::closed);
        assertThat(values()).extracting(DailyValue::accountId).contains(bankId);
    }

    @Test
    void sync_marksClosedInvestmentAccount() {
        when(investmentClient.getInvestmentAccounts(userId)).thenReturn(List.of(investmentAccount(false)));

        syncService.sync(userId);

        assertThat(accounts()).filteredOn(Account::closed)
                .extracting(Account::id).containsExactly(investmentId);
    }

    @Test
    void sync_asksOnlyForNewRates_onceItHasTheOldOnes() {
        syncService.sync(userId);
        verify(investmentClient).getFxRates(LocalDate.of(2026, 1, 5));

        syncService.sync(userId);

        verify(investmentClient).getFxRates(LocalDate.of(2026, 1, 6));
        assertThat(fxRateRepository.findFirstDate()).contains(LocalDate.of(2026, 1, 2));
    }

    @Test
    void sync_asksForOlderRates_whenAnOlderHistoryArrives() {
        syncService.sync(userId);
        when(bankAccountClient.getDailyBalances(bankId, userId)).thenReturn(List.of(balance("2020-03-01", "1.00")));

        syncService.sync(userId);

        verify(investmentClient).getFxRates(LocalDate.of(2020, 3, 1));
    }

    @Test
    void sync_asksForNoRates_whenThereAreNoValues() {
        when(investmentClient.getInvestmentAccounts(userId)).thenReturn(List.of());
        when(bankAccountClient.getBankAccounts(userId)).thenReturn(List.of());

        syncService.sync(userId);

        verify(investmentClient, never()).getFxRates(any());
    }

    private List<DailyValue> values() {
        return dailyValueRepository.find(List.of(investmentId, bankId));
    }

    private List<Account> accounts() {
        return accountRepository.find(userId).stream().map(AccountSummary::account).toList();
    }

    private InvestmentAccountDTO investmentAccount(boolean active) {
        InvestmentAccountDTO dto = new InvestmentAccountDTO();
        dto.setId(investmentId.toString());
        dto.setAccountType("IKE");
        dto.setCurrency("EUR");
        dto.setActive(active);
        return dto;
    }

    private BankAccountDTO bankAccount() {
        BankAccountDTO dto = new BankAccountDTO();
        dto.setId(bankId.toString());
        dto.setDisplayName("Main");
        dto.setCurrency("PLN");
        dto.setActive(true);
        return dto;
    }

    private static DailyValueDTO value(String date, String total) {
        DailyValueDTO dto = new DailyValueDTO();
        dto.setDate(date);
        dto.setTotal(total);
        return dto;
    }

    private static DailyBalanceDTO balance(String date, String balance) {
        DailyBalanceDTO dto = new DailyBalanceDTO();
        dto.setDate(date);
        dto.setBalance(balance);
        return dto;
    }

    private static BankTransactionDTO transaction(String date, String direction, String amount, String currency,
                                                  UUID category) {
        BankTransactionDTO dto = new BankTransactionDTO();
        dto.setBookingDate(date);
        dto.setDirection(direction);
        dto.setAmount(amount);
        dto.setCurrency(currency);
        if (category != null) {
            dto.setCategoryId(category.toString());
            dto.setCategoryName("Food");
            dto.setCategoryColor("#FF0000");
        }
        return dto;
    }

    private static HoldingDTO holding(UUID instrumentId, String quantity, String value) {
        HoldingDTO dto = new HoldingDTO();
        dto.setInstrumentId(instrumentId.toString());
        dto.setInstrumentName("Share");
        dto.setInstrumentType("STOCK");
        dto.setQuantity(quantity);
        dto.setCurrentValue(value);
        dto.setPriceCurrency("USD");
        dto.setPriceDate("2026-01-02");
        return dto;
    }

    private static FxRateDTO rate(String date) {
        FxRateDTO dto = new FxRateDTO();
        dto.setCurrency("EUR");
        dto.setDate(date);
        dto.setPlnRate("4.2");
        return dto;
    }
}
