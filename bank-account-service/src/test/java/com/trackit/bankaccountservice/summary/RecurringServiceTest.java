package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.dto.RecurringPaymentsResponseDTO;
import com.trackit.bankaccountservice.dto.RecurringPaymentsResponseDTO.NotRecurringResponseDTO;
import com.trackit.bankaccountservice.dto.RecurringPaymentsResponseDTO.RecurringPaymentResponseDTO;
import com.trackit.bankaccountservice.fx.Rates;
import com.trackit.bankaccountservice.fx.RatesClient;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.CategorizationStatus;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.CategoryRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import(RecurringService.class)
class RecurringServiceTest {

    @Autowired private RecurringService service;
    @Autowired private TransactionRepository repository;
    @Autowired private BankAccountRepository accountRepository;
    @Autowired private CategoryRepository categoryRepository;
    @MockitoBean private RatesClient ratesClient;
    @MockitoBean private Clock clock;

    private final UUID userId = UUID.randomUUID();
    private BankAccount account;

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(Instant.parse("2026-12-20T10:00:00Z"));
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
        when(ratesClient.since(any())).thenReturn(new Rates(List.of(
                new Rates.Rate("EUR", LocalDate.of(2026, 12, 18), new BigDecimal("4.00")))));
        account = new BankAccount();
        account.setUserId(userId);
        account.setName("Main");
        account.setCurrency("PLN");
        account.setActive(true);
        accountRepository.save(account);
        for (String month : List.of("10", "11", "12")) {
            add("Rent", "1000", "PLN", "2026-" + month + "-01", "HOUSING");
            add("Tool", "20", "EUR", "2026-" + month + "-05", "SUBSCRIPTIONS");
        }
    }

    @Test
    void find_addsUpWhatTheyCostAYear_inTheMainCurrency_theMostExpensiveFirst() {
        RecurringPaymentsResponseDTO found = service.find(userId, "PLN");

        assertThat(found.perYear()).isEqualTo("12960.00");
        assertThat(found.payments()).extracting(RecurringPaymentResponseDTO::payee, RecurringPaymentResponseDTO::perYear,
                RecurringPaymentResponseDTO::varies, RecurringPaymentResponseDTO::nextDate).containsExactly(
                org.assertj.core.groups.Tuple.tuple("Rent", "12000.00", true, "2027-01-01"),
                org.assertj.core.groups.Tuple.tuple("Tool", "960.00", false, "2027-01-05"));
        assertThat(service.find(UUID.randomUUID(), "PLN").payments()).isEmpty();
    }

    @Test
    void find_leavesTheTotalUnknown_withoutARate() {
        when(ratesClient.since(any())).thenReturn(Rates.none());

        assertThat(service.find(userId, "PLN").perYear()).isNull();
    }

    @Test
    void answer_hidesAPayee_andShowsItAgain() {
        service.answer(userId, "TOOL", "EUR", false);
        service.answer(userId, "Tool", "EUR", false);

        RecurringPaymentsResponseDTO without = service.find(userId, "PLN");
        assertThat(without.payments()).extracting(RecurringPaymentResponseDTO::payee).containsExactly("Rent");
        assertThat(without.perYear()).isEqualTo("12000.00");
        assertThat(without.hidden()).containsExactly(new NotRecurringResponseDTO("tool", "EUR"));

        service.answer(userId, "tool", "EUR", true);

        assertThat(service.find(userId, "PLN").payments()).hasSize(2);
    }

    private void add(String payee, String amount, String currency, String day, String category) {
        Transaction transaction = new Transaction();
        transaction.setAccount(account);
        transaction.setUserId(userId);
        transaction.setAmount(new BigDecimal(amount));
        transaction.setDirection(TransactionDirection.OUTBOUND);
        transaction.setCurrency(currency);
        transaction.setBookingDate(LocalDate.parse(day));
        transaction.setMerchantName(payee);
        transaction.setCategory(categoryRepository.findByCode(category).orElseThrow());
        transaction.setCategorizationStatus(CategorizationStatus.AUTO);
        repository.save(transaction);
    }
}
