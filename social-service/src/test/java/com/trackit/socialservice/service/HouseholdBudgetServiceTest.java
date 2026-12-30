package com.trackit.socialservice.service;

import com.trackit.socialservice.client.OwnerDataClient;
import com.trackit.socialservice.dto.HouseholdAccountDTO;
import com.trackit.socialservice.dto.HouseholdBudgetResponseDTO;
import com.trackit.socialservice.dto.HouseholdBudgetResponseDTO.HouseholdLimitResponseDTO;
import com.trackit.socialservice.dto.HouseholdBudgetUpdateDTO;
import com.trackit.socialservice.dto.HouseholdBudgetUpdateDTO.Limit;
import com.trackit.socialservice.dto.HouseholdSharingDTO;
import com.trackit.socialservice.dto.client.BankAccountDTO;
import com.trackit.socialservice.dto.client.BudgetSpendingDTO;
import com.trackit.socialservice.dto.client.BudgetSpendingDTO.Spending;
import com.trackit.socialservice.dto.client.CategoryDTO;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.model.HouseholdBudget.Period;
import com.trackit.socialservice.model.HouseholdLevel;
import com.trackit.socialservice.model.Profile;
import com.trackit.socialservice.repository.HouseholdBudgetRepository;
import com.trackit.socialservice.repository.ProfileRepository;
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
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import({HouseholdBudgetService.class, HouseholdAccounts.class, HouseholdCategories.class, HouseholdChoices.class,
        PartnerService.class, PeopleService.class, Audience.class, HouseholdBudgetServiceTest.Now.class})
class HouseholdBudgetServiceTest {

    @TestConfiguration
    static class Now {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-20T10:00:00Z"), ZoneId.of("UTC"));
        }
    }

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 20);
    private static final UUID GROCERIES = UUID.randomUUID();
    private static final UUID MY_DOG = UUID.randomUUID();
    private static final UUID THEIR_DOG = UUID.randomUUID();

    @Autowired private HouseholdBudgetService service;
    @Autowired private HouseholdBudgetRepository repository;
    @Autowired private PartnerService partners;
    @Autowired private ProfileRepository profiles;
    @MockitoBean private OwnerDataClient owners;

    private final UUID myBank = UUID.randomUUID();
    private final UUID theirBank = UUID.randomUUID();
    private UUID me;
    private UUID ola;

    @BeforeEach
    void setUp() {
        me = profile("marcin");
        ola = profile("ola");
        when(owners.bankAccounts(me)).thenReturn(List.of(bank(myBank)));
        when(owners.bankAccounts(ola)).thenReturn(List.of(bank(theirBank)));
        CategoryDTO groceries = new CategoryDTO(GROCERIES, "Groceries", "GROCERIES", List.of());
        when(owners.categories(me)).thenReturn(List.of(groceries, new CategoryDTO(MY_DOG, "Dog", null, List.of())));
        when(owners.categories(ola)).thenReturn(List.of(groceries, new CategoryDTO(THEIR_DOG, "dog", null, List.of())));
    }

    @Test
    void budget_isNotFound_withoutAPartner() {
        assertThatThrownBy(() -> service.budget(me, null, "PLN")).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> save(me, "PLN", new Limit("GROCERIES", null, BigDecimal.ONE))).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void budget_isEmpty_andAsksNobody_beforeAnyLimits() {
        together(HouseholdLevel.PAYMENTS);

        assertThat(service.budget(me, null, "EUR"))
                .isEqualTo(new HouseholdBudgetResponseDTO("MONTH", 1, null, null, "EUR", List.of()));
        verify(owners, never()).sharedSpending(any(), any(), any(), anyInt(), any(), any());
    }

    @Test
    void budget_addsUpBothPeople_andIsTheSameForBoth_inItsOwnCurrency() {
        together(HouseholdLevel.PAYMENTS);
        save(ola, "EUR", new Limit("GROCERIES", null, new BigDecimal("500")), new Limit(null, " Dog ", new BigDecimal("80")));
        spent(me, myBank, "0", new Spending(GROCERIES, new BigDecimal("100"), new BigDecimal("20")),
                new Spending(null, new BigDecimal("999"), BigDecimal.ZERO));
        spent(ola, theirBank, null, new Spending(GROCERIES, new BigDecimal("50"), new BigDecimal("5")),
                new Spending(THEIR_DOG, new BigDecimal("30"), new BigDecimal("1")));

        HouseholdBudgetResponseDTO mine = service.budget(me, null, "PLN");

        assertThat(mine).isEqualTo(new HouseholdBudgetResponseDTO("MONTH", 10, "2026-12-10", "2027-01-09", "EUR", List.of(
                new HouseholdLimitResponseDTO("GROCERIES", "GROCERIES", null, "500.00", "150.00", "25.00"),
                new HouseholdLimitResponseDTO("own:dog", null, "Dog", "80.00", "30.00", "1.00"))));
        assertThat(service.budget(ola, null, "PLN")).isEqualTo(mine);
    }

    @Test
    void budget_doesNotKnowWhatIsUsual_whenOnePersonsHistoryIsTooShort() {
        together(HouseholdLevel.PAYMENTS);
        save(me, "PLN", new Limit("GROCERIES", null, new BigDecimal("500")));
        spent(me, myBank, "0", new Spending(GROCERIES, new BigDecimal("100"), new BigDecimal("20")));
        spent(ola, theirBank, null);

        HouseholdLimitResponseDTO limit = service.budget(me, null, "PLN").limits().getFirst();

        assertThat(limit.spent()).isEqualTo("100.00");
        assertThat(limit.usuallyLeft()).isNull();
    }

    @Test
    void budget_asksForNothing_whenOnlyBalancesAreShared() {
        together(HouseholdLevel.BALANCE);
        save(me, "PLN", new Limit("GROCERIES", null, new BigDecimal("500")));

        assertThat(service.budget(me, null, "PLN").from()).isNull();
        verify(owners, never()).sharedSpending(any(), any(), any(), anyInt(), any(), any());
    }

    @Test
    void save_replacesEverything_andItGoesWithTheHousehold() {
        together(HouseholdLevel.BALANCE);
        save(me, "PLN", new Limit("GROCERIES", null, new BigDecimal("500")), new Limit(null, "Dog", BigDecimal.ONE));
        repository.flush();
        save(ola, "PLN", new Limit("GROCERIES", null, new BigDecimal("400")));
        repository.flush();

        assertThat(service.budget(me, null, "PLN").limits()).extracting(HouseholdLimitResponseDTO::limit).containsExactly("400.00");

        partners.end(ola);
        assertThat(repository.count()).isZero();
    }

    @Test
    void save_refusesWhatIsntALimit() {
        together(HouseholdLevel.BALANCE);

        assertRefused(new Limit("GROCERIES", null, new BigDecimal("-1")));
        assertRefused(new Limit("GROCERIES", null, null));
        assertRefused(new Limit("own:x", null, BigDecimal.ONE));
        assertRefused(new Limit(null, " ", BigDecimal.ONE));
        assertRefused(new Limit(null, "Dog", BigDecimal.ONE), new Limit(null, "dog", BigDecimal.ONE));
        assertThatThrownBy(() -> service.save(me, new HouseholdBudgetUpdateDTO(Period.WEEK, 8, "PLN", List.of())))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private void assertRefused(Limit... limits) {
        assertThatThrownBy(() -> save(me, "PLN", limits)).isInstanceOf(IllegalArgumentException.class);
    }

    private void save(UUID user, String currency, Limit... limits) {
        service.save(user, new HouseholdBudgetUpdateDTO(Period.MONTH, 10, currency, List.of(limits)));
    }

    private void spent(UUID owner, UUID account, String usually, Spending... categories) {
        when(owners.sharedSpending(eq(owner), eq(List.of(account)), eq("MONTH"), eq(10), eq(TODAY), any()))
                .thenReturn(new BudgetSpendingDTO(LocalDate.of(2026, 12, 10), LocalDate.of(2027, 1, 9), List.of(categories),
                        new Spending(null, BigDecimal.ZERO, usually == null ? null : new BigDecimal(usually))));
    }

    private void together(HouseholdLevel level) {
        partners.invite(me, ola, new HouseholdSharingDTO(false, List.of(new HouseholdAccountDTO(myBank, level))));
        partners.accept(ola, me, new HouseholdSharingDTO(false, List.of(new HouseholdAccountDTO(theirBank, level))));
    }

    private static BankAccountDTO bank(UUID id) {
        return new BankAccountDTO(id, "Everyday", "Erste", "PL" + id, "CURRENT", true);
    }

    private UUID profile(String handle) {
        Profile profile = new Profile();
        profile.setUserId(UUID.randomUUID());
        profile.setHandle(handle);
        profile.setDisplayName(handle);
        return profiles.saveAndFlush(profile).getUserId();
    }
}
