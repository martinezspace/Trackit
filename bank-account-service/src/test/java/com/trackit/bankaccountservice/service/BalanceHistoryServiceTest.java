package com.trackit.bankaccountservice.service;

import com.trackit.bankaccountservice.dto.DailyBalanceResponseDTO;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.BankConnection;
import com.trackit.bankaccountservice.model.ConnectionStatus;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.BankConnectionRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.trackit.bankaccountservice.model.TransactionDirection.INBOUND;
import static com.trackit.bankaccountservice.model.TransactionDirection.OUTBOUND;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@Import(BalanceHistoryService.class)
class BalanceHistoryServiceTest {

    @Autowired
    private BalanceHistoryService balanceHistoryService;
    @Autowired
    private BankConnectionRepository connectionRepository;
    @Autowired
    private BankAccountRepository accountRepository;
    @Autowired
    private TransactionRepository transactionRepository;

    private final UUID userId = UUID.randomUUID();
    private BankAccount account;

    //The bank said 1000 PLN on 10 January
    @BeforeEach
    void setUp() {
        BankConnection connection = new BankConnection();
        connection.setUserId(userId);
        connection.setInstitutionId("BANK");
        connection.setInstitutionName("Bank");
        connection.setCredentialsId("credentials");
        connection.setStatus(ConnectionStatus.ACTIVE);
        connectionRepository.save(connection);

        account = new BankAccount();
        account.setConnection(connection);
        account.setUserId(userId);
        account.setExternalAccountId("external");
        account.setName("Account");
        account.setCurrency("PLN");
        account.setCurrentBalance(new BigDecimal("1000.00"));
        account.setBalanceUpdatedAt(day(10).atTime(8, 0));
        accountRepository.save(account);
    }

    @Test
    void getDailyBalances_worksBackwardsFromTheLatestBalance() {
        transaction(6, INBOUND, "500.00");
        transaction(8, OUTBOUND, "200.00");
        transaction(8, OUTBOUND, "50.00");
        transaction(10, INBOUND, "100.00");

        List<DailyBalanceResponseDTO> days = balances();

        assertThat(days).extracting(DailyBalanceResponseDTO::getDate).containsExactly(
                "2026-01-06", "2026-01-07", "2026-01-08", "2026-01-09", "2026-01-10");
        assertThat(days).extracting(DailyBalanceResponseDTO::getBalance).containsExactly(
                "1150.00", "1150.00", "900.00", "900.00", "1000.00");
    }

    @Test
    void getDailyBalances_canGoBelowZero() {
        transaction(8, INBOUND, "100.00");
        transaction(9, INBOUND, "1200.00");

        assertThat(balances()).extracting(DailyBalanceResponseDTO::getBalance)
                .containsExactly("-200.00", "1000.00", "1000.00");
    }

    @Test
    void getDailyBalances_ignoresWhatTheBankBalanceDoesNotInclude() {
        transaction(9, OUTBOUND, "10.00");
        transaction(9, OUTBOUND, "77.00").setManual(true);
        transaction(11, OUTBOUND, "99.00");

        assertThat(balances()).extracting(DailyBalanceResponseDTO::getBalance).containsExactly("1000.00", "1000.00");
    }

    @Test
    void getDailyBalances_stopsAtTransactionInAnotherCurrency() {
        transaction(5, OUTBOUND, "10.00");
        transaction(8, OUTBOUND, "20.00").setCurrency("EUR");
        transaction(9, OUTBOUND, "30.00");

        List<DailyBalanceResponseDTO> days = balances();

        assertThat(days).extracting(DailyBalanceResponseDTO::getDate)
                .containsExactly("2026-01-08", "2026-01-09", "2026-01-10");
        assertThat(days.get(0).getBalance()).isEqualTo("1030.00");
    }

    @Test
    void getDailyBalances_returnsOnlyTheLatest_whenThereAreNoTransactions() {
        assertThat(balances()).extracting(DailyBalanceResponseDTO::getDate).containsExactly("2026-01-10");
    }

    @Test
    void getDailyBalances_returnsNothing_whenTheBankNeverGaveABalance() {
        account.setCurrentBalance(null);
        transaction(9, OUTBOUND, "10.00");

        assertThat(balances()).isEmpty();
    }

    @Test
    void getDailyBalances_throwsException_whenAccountBelongsToSomeoneElse() {
        assertThatThrownBy(() -> balanceHistoryService.getDailyBalances(account.getId(), UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private List<DailyBalanceResponseDTO> balances() {
        return balanceHistoryService.getDailyBalances(account.getId(), userId);
    }

    private static LocalDate day(int day) {
        return LocalDate.of(2026, 1, day);
    }

    private Transaction transaction(int day, TransactionDirection direction, String amount) {
        Transaction transaction = new Transaction();
        transaction.setAccount(account);
        transaction.setUserId(userId);
        transaction.setExternalId(UUID.randomUUID().toString());
        transaction.setAmount(new BigDecimal(amount));
        transaction.setDirection(direction);
        transaction.setCurrency("PLN");
        transaction.setBookingDate(day(day));
        return transactionRepository.save(transaction);
    }
}
