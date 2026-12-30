package com.trackit.bankaccountservice.goal;

import com.trackit.bankaccountservice.dto.GoalRequestDTO;
import com.trackit.bankaccountservice.dto.GoalResponseDTO;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.fx.Rates;
import com.trackit.bankaccountservice.fx.RatesClient;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.Goal.AccountSource;
import com.trackit.bankaccountservice.model.GoalKind;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.GoalRepository;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import(GoalService.class)
class GoalServiceTest {

    @Autowired private GoalService service;
    @Autowired private GoalRepository repository;
    @Autowired private BankAccountRepository accountRepository;
    @MockitoBean private RatesClient ratesClient;
    @MockitoBean private Clock clock;

    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(Instant.parse("2026-12-10T10:00:00Z"));
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
    }

    @Test
    void add_keepsOnlyWhatItsKindHas() {
        UUID investments = UUID.randomUUID();
        LocalDate due = LocalDate.of(2027, 6, 1);
        service.add(userId, new GoalRequestDTO(GoalKind.NAMED, " Japan ", amount("9000"), 5, "PLN", due, null, null, amount("100")));
        service.add(userId, new GoalRequestDTO(GoalKind.EMERGENCY_FUND, "x", amount("1"), 6, "PLN", due, investments,
                AccountSource.INVESTMENT, amount("1")));
        service.add(userId, new GoalRequestDTO(GoalKind.NET_WORTH, "x", amount("1000000"), 6, "PLN", due, investments,
                AccountSource.INVESTMENT, amount("1")));

        assertThat(service.goals(userId, "PLN")).usingRecursiveFieldByFieldElementComparatorIgnoringFields("id").containsExactlyInAnyOrder(
                new GoalResponseDTO(null, "NAMED", "Japan", "9000.00", null, "PLN", "2027-06-01", null, null, "100.00"),
                new GoalResponseDTO(null, "EMERGENCY_FUND", null, null, 6, "PLN", null, investments.toString(), "INVESTMENT", null),
                new GoalResponseDTO(null, "NET_WORTH", null, "1000000.00", null, "PLN", null, null, null, null));
        assertThat(service.goals(UUID.randomUUID(), "PLN")).isEmpty();
    }

    @Test
    void add_refusesASecondOneOfAKind_exceptForNamedGoals() {
        service.add(userId, named("Japan", "9000"));
        service.add(userId, named("Bike", "3000"));
        service.add(userId, savings("1000"));

        assertThatThrownBy(() -> service.add(userId, savings("2000"))).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("You already have this goal");
        service.add(UUID.randomUUID(), savings("2000"));
    }

    @Test
    void add_refusesAGoalWithSomethingMissing() {
        assertThatThrownBy(() -> service.add(userId, named(" ", "9000"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.add(userId, savings(null))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.add(userId, new GoalRequestDTO(GoalKind.EMERGENCY_FUND, null, null, null, "PLN", null,
                null, null, null))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.add(userId, new GoalRequestDTO(GoalKind.NAMED, "Japan", amount("1"), null, "PLN", null,
                UUID.randomUUID(), null, null))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void add_refusesSomeoneElsesBankAccount() {
        BankAccount theirs = account(UUID.randomUUID());

        assertThatThrownBy(() -> service.add(userId, in(theirs))).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void change_replacesTheAccountWithATypedAmount_butNeverTheKindOrSomeoneElses() {
        UUID id = service.add(userId, in(account(userId)));
        assertThat(service.goals(userId, "PLN").getFirst().saved()).isNull();

        service.change(userId, id, new GoalRequestDTO(GoalKind.NAMED, "Car", amount("50"), null, "PLN", null, null, null, null));

        GoalResponseDTO changed = service.goals(userId, "PLN").getFirst();
        assertThat(changed.accountId()).isNull();
        assertThat(changed.accountSource()).isNull();
        assertThat(changed.saved()).isEqualTo("0.00");
        assertThatThrownBy(() -> service.change(userId, id, savings("5"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.change(UUID.randomUUID(), id, named("x", "5"))).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.remove(UUID.randomUUID(), id)).isInstanceOf(ResourceNotFoundException.class);
        service.remove(userId, id);
        assertThat(service.goals(userId, "PLN")).isEmpty();
    }

    @Test
    void goals_areConverted_andUnknownWithoutARate() {
        service.add(userId, named("Japan", "9000"));
        when(ratesClient.since(any())).thenReturn(new Rates(List.of(
                new Rates.Rate("EUR", LocalDate.of(2026, 12, 9), new BigDecimal("4.50")))), Rates.none());

        assertThat(service.goals(userId, "EUR").getFirst().target()).isEqualTo("2000.00");
        assertThat(service.goals(userId, "EUR").getFirst().target()).isNull();
    }

    @Test
    void forgetAccount_keepsTheGoal() {
        BankAccount account = account(userId);
        UUID id = service.add(userId, in(account));
        repository.flush();

        repository.forgetAccount(account.getId());
        repository.flush();

        assertThat(repository.existsById(id)).isTrue();
    }

    private GoalRequestDTO named(String name, String target) {
        return new GoalRequestDTO(GoalKind.NAMED, name, amount(target), null, "PLN", null, null, null, null);
    }

    private GoalRequestDTO savings(String target) {
        return new GoalRequestDTO(GoalKind.MONTHLY_SAVINGS, null, amount(target), null, "PLN", null, null, null, null);
    }

    private GoalRequestDTO in(BankAccount account) {
        return new GoalRequestDTO(GoalKind.NAMED, "Car", amount("50000"), null, "PLN", null, account.getId(), AccountSource.BANK, null);
    }

    private BankAccount account(UUID owner) {
        BankAccount created = new BankAccount();
        created.setUserId(owner);
        created.setName("Savings");
        created.setCurrency("PLN");
        created.setActive(true);
        return accountRepository.save(created);
    }

    private static BigDecimal amount(String amount) {
        return amount == null ? null : new BigDecimal(amount);
    }
}
