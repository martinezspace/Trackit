package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.dto.BankBalancesResponseDTO;
import com.trackit.bankaccountservice.dto.BankBalancesResponseDTO.BalanceAccountResponseDTO;
import com.trackit.bankaccountservice.dto.BankBalancesResponseDTO.BalanceDayResponseDTO;
import com.trackit.bankaccountservice.fx.Rates;
import com.trackit.bankaccountservice.fx.RatesClient;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.CategorizationStatus;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import com.trackit.bankaccountservice.service.BalanceHistoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static com.trackit.bankaccountservice.model.TransactionDirection.INBOUND;
import static com.trackit.bankaccountservice.model.TransactionDirection.OUTBOUND;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import({BankBalancesService.class, BalanceHistoryService.class, BankBalancesServiceTest.FixedClock.class})
class BankBalancesServiceTest {

    @TestConfiguration
    static class FixedClock {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired private BankBalancesService service;
    @Autowired private BankAccountRepository accountRepository;
    @Autowired private TransactionRepository transactionRepository;
    @MockitoBean private RatesClient ratesClient;

    private final UUID userId = UUID.randomUUID();

    @Test
    void balances_addUpTheAccounts_fromTheirFirstKnownDay_andKeepTheLastBalanceUntilToday() {
        //1000 at the end of the 5th, after 200 came in that day and 50 went out on the 3rd
        BankAccount main = account("PLN", "1000.00", LocalDate.of(2026, 12, 5));
        transaction(main, OUTBOUND, "50.00", LocalDate.of(2026, 12, 3));
        transaction(main, INBOUND, "200.00", LocalDate.of(2026, 12, 5));
        BankAccount savings = account("PLN", "500.00", LocalDate.of(2026, 12, 4));
        transaction(savings, INBOUND, "100.00", LocalDate.of(2026, 12, 4));

        BankBalancesResponseDTO result = service.balances(userId, null, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), "PLN");

        //Nothing counts before the 3rd, and the days stop today, the 10th
        assertThat(result.getDays()).extracting(BalanceDayResponseDTO::getDate, BalanceDayResponseDTO::getBalance)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("2026-12-01", "0.00"),
                        org.assertj.core.groups.Tuple.tuple("2026-12-02", "0.00"),
                        org.assertj.core.groups.Tuple.tuple("2026-12-03", "800.00"),
                        org.assertj.core.groups.Tuple.tuple("2026-12-04", "1300.00"),
                        org.assertj.core.groups.Tuple.tuple("2026-12-05", "1500.00"),
                        org.assertj.core.groups.Tuple.tuple("2026-12-06", "1500.00"),
                        org.assertj.core.groups.Tuple.tuple("2026-12-07", "1500.00"),
                        org.assertj.core.groups.Tuple.tuple("2026-12-08", "1500.00"),
                        org.assertj.core.groups.Tuple.tuple("2026-12-09", "1500.00"),
                        org.assertj.core.groups.Tuple.tuple("2026-12-10", "1500.00"));
        verifyNoInteractions(ratesClient);
    }

    @Test
    void balances_countOnlyTheGivenAccounts() {
        BankAccount shared = account("PLN", "300.00", LocalDate.of(2026, 12, 1));
        account("PLN", "9000.00", LocalDate.of(2026, 12, 1));

        BankBalancesResponseDTO result = service.balances(userId, java.util.List.of(shared.getId()),
                LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 2), "PLN");

        assertThat(result.getDays()).extracting(BalanceDayResponseDTO::getBalance).containsExactly("300.00");
        assertThat(result.getAccounts()).singleElement()
                .satisfies(only -> assertThat(only.getAccountId()).isEqualTo(shared.getId().toString()));
    }

    @Test
    void balances_leaveOutAnAccountWhoseBalanceIsntKnown_andOneAfterItWasClosed() {
        account("PLN", "300.00", LocalDate.of(2026, 12, 1));
        BankAccount card = account("PLN", null, null);
        BankAccount old = account("PLN", "40.00", LocalDate.of(2026, 12, 1));
        old.setActive(false);
        old.setClosedOn(LocalDate.of(2026, 12, 2));
        accountRepository.save(old);

        BankBalancesResponseDTO result = service.balances(userId, null, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3), "PLN");

        assertThat(result.getDays()).extracting(BalanceDayResponseDTO::getBalance).containsExactly("340.00", "340.00", "300.00");
        assertThat(result.getAccounts()).filteredOn(account -> account.getAccountId().equals(card.getId().toString()))
                .extracting(BalanceAccountResponseDTO::isCounted).containsExactly(false);
    }

    @Test
    void balances_countAnOpenDeposit_soTheTotalStaysTheSame() {
        BankAccount main = account("PLN", "300.00", LocalDate.of(2026, 12, 5));
        Transaction opening = transaction(main, OUTBOUND, "700.00", LocalDate.of(2026, 12, 3), "Otwarcie lokaty");
        LocalDate from = LocalDate.of(2026, 12, 3);
        LocalDate to = LocalDate.of(2026, 12, 4);

        BankBalancesResponseDTO all = service.balances(userId, null, from, to, "PLN");
        BankBalancesResponseDTO chosen = service.balances(userId, List.of(main.getId()), from, to, "PLN");

        assertThat(all.getDays()).extracting(BalanceDayResponseDTO::getBalance).containsExactly("1000.00", "1000.00");
        assertThat(all.getDeposits()).singleElement().satisfies(deposit -> {
            assertThat(deposit.getTransactionId()).isEqualTo(opening.getId().toString());
            assertThat(deposit.getOpenedOn()).isEqualTo("2026-12-03");
            assertThat(deposit.getAmount()).isEqualTo("700.00");
        });
        //A partner who sees this account wasn't shown the deposits
        assertThat(chosen.getDays()).extracting(BalanceDayResponseDTO::getBalance).containsExactly("300.00", "300.00");
        assertThat(chosen.getDeposits()).isEmpty();
    }

    @Test
    void balances_convertEachDayAtItsOwnRate() {
        account("EUR", "100.00", LocalDate.of(2026, 12, 1));
        when(ratesClient.since(any())).thenReturn(new Rates(List.of(
                new Rates.Rate("EUR", LocalDate.of(2026, 12, 1), new BigDecimal("4.00")),
                new Rates.Rate("EUR", LocalDate.of(2026, 12, 2), new BigDecimal("4.50")))));

        BankBalancesResponseDTO result = service.balances(userId, null, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2), "PLN");

        assertThat(result.getDays()).extracting(BalanceDayResponseDTO::getBalance).containsExactly("400.00", "450.00");
        assertThat(result.getAccounts().getFirst().getBalance()).isEqualTo("450.00");
    }

    @Test
    void balances_throwException_whenTheCurrencyIsNotOneOfTheChoices() {
        assertThatThrownBy(() -> service.balances(userId, null, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2), "GBP"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private BankAccount account(String currency, String balance, LocalDate balanceDay) {
        BankAccount account = new BankAccount();
        account.setUserId(userId);
        account.setName("Account");
        account.setCurrency(currency);
        account.setCurrentBalance(balance == null ? null : new BigDecimal(balance));
        account.setBalanceUpdatedAt(balanceDay == null ? null : balanceDay.atStartOfDay());
        return accountRepository.save(account);
    }

    private void transaction(BankAccount account, TransactionDirection direction, String amount, LocalDate day) {
        transaction(account, direction, amount, day, null);
    }

    private Transaction transaction(BankAccount account, TransactionDirection direction, String amount, LocalDate day,
                                    String description) {
        Transaction transaction = new Transaction();
        transaction.setAccount(account);
        transaction.setUserId(userId);
        transaction.setAmount(new BigDecimal(amount));
        transaction.setDirection(direction);
        transaction.setCurrency(account.getCurrency());
        transaction.setBookingDate(day);
        transaction.setCategorizationStatus(CategorizationStatus.UNCATEGORIZED);
        transaction.setDescription(description);
        return transactionRepository.save(transaction);
    }
}
