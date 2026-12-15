package com.trackit.analyticsservice.service;

import com.trackit.analyticsservice.client.BankAccountServiceClient;
import com.trackit.analyticsservice.client.InvestmentServiceClient;
import com.trackit.analyticsservice.dto.client.bank.BankAccountDTO;
import com.trackit.analyticsservice.dto.client.bank.DailyBalanceDTO;
import com.trackit.analyticsservice.dto.client.investment.DailyValueDTO;
import com.trackit.analyticsservice.dto.client.investment.FxRateDTO;
import com.trackit.analyticsservice.dto.client.investment.InvestmentAccountDTO;
import com.trackit.analyticsservice.exception.SourceUnavailableException;
import com.trackit.analyticsservice.model.Account;
import com.trackit.analyticsservice.model.DailyValue;
import com.trackit.analyticsservice.repository.AccountValueRepository;
import com.trackit.analyticsservice.repository.FxRateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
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

@DataJpaTest
@Import({DailyValueSyncService.class, AccountValueRepository.class, FxRateRepository.class})
class DailyValueSyncServiceTest {

    @Autowired
    private DailyValueSyncService syncService;
    @Autowired
    private AccountValueRepository accountValueRepository;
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

        assertThat(accountValueRepository.findAccounts(userId)).extracting(Account::id)
                .containsExactlyInAnyOrder(investmentId, bankId);
        assertThat(values()).containsExactlyInAnyOrder(
                new DailyValue(investmentId, LocalDate.of(2026, 1, 5), new BigDecimal("100.00")),
                new DailyValue(investmentId, LocalDate.of(2026, 1, 6), null),
                new DailyValue(bankId, LocalDate.of(2026, 1, 6), new BigDecimal("-20.00")));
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
        assertThat(accountValueRepository.findAccounts(userId)).noneMatch(Account::closed);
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

        assertThat(accountValueRepository.findAccounts(userId)).filteredOn(account -> account.id().equals(bankId))
                .singleElement().matches(Account::closed);
        assertThat(values()).extracting(DailyValue::accountId).contains(bankId);
    }

    @Test
    void sync_marksClosedInvestmentAccount() {
        when(investmentClient.getInvestmentAccounts(userId)).thenReturn(List.of(investmentAccount(false)));

        syncService.sync(userId);

        assertThat(accountValueRepository.findAccounts(userId)).filteredOn(Account::closed)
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
        return accountValueRepository.findValues(userId);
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

    private static FxRateDTO rate(String date) {
        FxRateDTO dto = new FxRateDTO();
        dto.setCurrency("EUR");
        dto.setDate(date);
        dto.setPlnRate("4.2");
        return dto;
    }
}
