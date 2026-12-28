package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.dto.RepaymentsResponseDTO.RepaymentResponseDTO;
import com.trackit.bankaccountservice.dto.SharedExpenseResponseDTO;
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

import static com.trackit.bankaccountservice.model.TransactionDirection.INBOUND;
import static com.trackit.bankaccountservice.model.TransactionDirection.OUTBOUND;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import({RepaymentService.class, SharedExpenses.class})
class SharedExpensesTest {

    @Autowired private RepaymentService service;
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
                new Rates.Rate("EUR", LocalDate.of(2026, 4, 1), new BigDecimal("4.00")))));
        account = new BankAccount();
        account.setUserId(userId);
        account.setName("Main");
        account.setCurrency("PLN");
        account.setActive(true);
        accountRepository.save(account);
    }

    @Test
    void severalPeopleSendingMoneyAroundALargeExpense_areSuggested_howeverTheirMoneyIsFiled() {
        Transaction house = add(OUTBOUND, "1000", "EUR", "2026-06-12", "Booking", "TRAVEL");
        Transaction first = add(INBOUND, "300", "PLN", "2026-05-10", "Jan", "OTHER_SPENDING");
        Transaction second = add(INBOUND, "300", "PLN", "2026-05-11", "Jan", null);
        Transaction ewa = add(INBOUND, "600", "PLN", "2026-06-20", "Ewa", "FAMILY_FRIENDS");
        Transaction max = add(INBOUND, "600", "PLN", "2026-06-20", "Max", "REFUNDS");
        Transaction leo = add(INBOUND, "600", "PLN", "2026-06-25", "Leo", null);
        //Something smaller, from someone who also paid for the house
        Transaction pizza = add(INBOUND, "40", "PLN", "2026-06-13", "Ewa", "FAMILY_FRIENDS");
        add(INBOUND, "2000", "PLN", "2026-06-10", "Firma", "SALARY");

        assertThat(service.suggestions(userId, "PLN")).containsExactly(new SharedExpenseResponseDTO(
                house.getId().toString(), "Booking", "2026-06-12", 4, "PLN", "2400.00"));
        List<RepaymentResponseDTO> offered = service.find(userId, house.getId(), "PLN").payments();
        assertThat(offered.stream().filter(RepaymentResponseDTO::suggested).map(RepaymentResponseDTO::id))
                .containsExactlyInAnyOrder(first.getId().toString(), second.getId().toString(), ewa.getId().toString(),
                        max.getId().toString(), leo.getId().toString());
        assertThat(offered.getLast().id()).isEqualTo(pizza.getId().toString());
    }

    @Test
    void anExpenseIsntSuggestedAgain_onceTheUserAnswered_evenThatNobodyPaid() {
        Transaction house = add(OUTBOUND, "4000", "PLN", "2026-06-12", "Booking", "TRAVEL");
        //Smaller, and the same payments would fit it too
        add(OUTBOUND, "2000", "PLN", "2026-06-13", "Shop", "SHOPPING");
        add(INBOUND, "1000", "PLN", "2026-06-20", "Jan", null);
        add(INBOUND, "1000", "PLN", "2026-06-20", "Ewa", null);
        assertThat(service.suggestions(userId, "PLN")).extracting(SharedExpenseResponseDTO::id)
                .containsExactly(house.getId().toString());

        service.save(userId, house.getId(), List.of());

        assertThat(service.suggestions(userId, "PLN")).isEmpty();
        assertThat(service.find(userId, house.getId(), "PLN").payments()).noneMatch(RepaymentResponseDTO::suggested);
    }

    @Test
    void nothingIsSuggested_forOnePerson_smallExpenses_refunds_orThoseWhoOftenSendThatMuch() {
        add(OUTBOUND, "2000", "PLN", "2026-02-10", "Hotel", "TRAVEL");
        add(INBOUND, "1000", "PLN", "2026-02-12", "Jan", null);
        add(INBOUND, "50", "PLN", "2026-02-12", "Ewa", null);

        add(OUTBOUND, "499", "PLN", "2026-05-10", "Restaurant", "EATING_OUT");
        add(INBOUND, "100", "PLN", "2026-05-10", "Jan", null);
        add(INBOUND, "100", "PLN", "2026-05-10", "Ewa", null);

        //A gift from two people, filed as a refund, and the shop itself
        add(OUTBOUND, "1500", "PLN", "2026-08-10", "Shop", "SHOPPING");
        add(INBOUND, "300", "PLN", "2026-08-10", "Shop", "SHOPPING");
        add(INBOUND, "500", "PLN", "2026-08-10", "Mum", "REFUNDS");
        add(INBOUND, "500", "PLN", "2026-08-10", "Dad", "REFUNDS");

        //On scattered days
        add(OUTBOUND, "600", "PLN", "2026-06-20", "Tavern", "EATING_OUT");
        add(INBOUND, "90", "PLN", "2026-06-01", "Max", "FAMILY_FRIENDS");
        add(INBOUND, "70", "PLN", "2026-07-10", "Leo", "FAMILY_FRIENDS");

        //Pay nobody has sorted yet
        add(OUTBOUND, "9000", "PLN", "2026-11-10", "Car", null);
        for (String month : List.of("08", "09", "11")) add(INBOUND, "5000", "PLN", "2026-" + month + "-28", "Firma", null);
        add(INBOUND, "1000", "PLN", "2026-11-12", "Jan", null);

        assertThat(service.suggestions(userId, "PLN")).isEmpty();
    }

    private Transaction add(TransactionDirection direction, String amount, String currency, String day, String party,
                            String category) {
        Transaction transaction = new Transaction();
        transaction.setAccount(account);
        transaction.setUserId(userId);
        transaction.setAmount(new BigDecimal(amount));
        transaction.setDirection(direction);
        transaction.setCurrency(currency);
        transaction.setBookingDate(LocalDate.parse(day));
        transaction.setMerchantName(party);
        transaction.setCategory(category == null ? null : categoryRepository.findByCode(category).orElseThrow());
        transaction.setCategorizationStatus(category == null ? CategorizationStatus.UNCATEGORIZED : CategorizationStatus.AUTO);
        return repository.save(transaction);
    }
}
