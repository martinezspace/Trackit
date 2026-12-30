package com.trackit.bankaccountservice.budget;

import com.trackit.bankaccountservice.category.SystemCategory;
import com.trackit.bankaccountservice.dto.BudgetResponseDTO;
import com.trackit.bankaccountservice.dto.BudgetResponseDTO.BudgetLimitResponseDTO;
import com.trackit.bankaccountservice.dto.BudgetSpendingResponseDTO;
import com.trackit.bankaccountservice.dto.BudgetUpdateDTO;
import com.trackit.bankaccountservice.dto.BudgetUpdateDTO.Limit;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.fx.Rates;
import com.trackit.bankaccountservice.fx.RatesClient;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.model.CategorizationStatus;
import com.trackit.bankaccountservice.model.Category;
import com.trackit.bankaccountservice.model.CategoryType;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.CategoryRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static com.trackit.bankaccountservice.category.SystemCategory.EATING_OUT;
import static com.trackit.bankaccountservice.category.SystemCategory.GROCERIES;
import static com.trackit.bankaccountservice.category.SystemCategory.HOUSING;
import static com.trackit.bankaccountservice.category.SystemCategory.SALARY;
import static com.trackit.bankaccountservice.model.TransactionDirection.INBOUND;
import static com.trackit.bankaccountservice.model.TransactionDirection.OUTBOUND;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DataJpaTest(includeFilters = @ComponentScan.Filter(type = FilterType.REGEX,
        pattern = ".*\\.(BudgetService|SpendingPace|FlowReader)"))
class BudgetServiceTest {

    @Autowired private BudgetService service;
    @Autowired private BankAccountRepository accountRepository;
    @Autowired private TransactionRepository transactionRepository;
    @Autowired private CategoryRepository categoryRepository;
    @MockitoBean private RatesClient ratesClient;
    @MockitoBean private Clock clock;

    private final UUID userId = UUID.randomUUID();
    private BankAccount account;

    @BeforeEach
    void setUp() {
        when(clock.instant()).thenReturn(Instant.parse("2026-12-10T10:00:00Z"));
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
        account = account("PLN");
    }

    @Test
    void budget_isACalendarMonthWithoutLimits_whenNothingWasSet() {
        BudgetResponseDTO budget = service.budget(userId, null, "PLN");

        assertThat(budget).isEqualTo(new BudgetResponseDTO("MONTH", 1, "2026-12-01", "2026-12-31", "PLN", List.of()));
    }

    @Test
    void budget_countsSpendingLessMoneyBack_fromEveryAccount_inThePeriodOnly() {
        save("MONTH", 5, limit(GROCERIES, "500"));
        spend("100", "2026-12-05", GROCERIES);
        spend("40", "2026-12-09", GROCERIES);
        add(account("PLN"), OUTBOUND, "10", "2026-12-06", GROCERIES);
        add(account, INBOUND, "30", "2026-12-08", GROCERIES);
        spend("999", "2026-12-04", GROCERIES);
        spend("999", "2026-12-07", EATING_OUT);

        BudgetResponseDTO budget = service.budget(userId, null, "PLN");

        assertThat(budget.from()).isEqualTo("2026-12-05");
        assertThat(budget.to()).isEqualTo("2027-01-04");
        assertThat(budget.limits()).extracting(BudgetLimitResponseDTO::categoryId, BudgetLimitResponseDTO::limit,
                BudgetLimitResponseDTO::spent).containsExactly(tuple(idOf(GROCERIES).toString(), "500.00", "120.00"));
        verify(ratesClient, never()).since(any());
    }

    @Test
    void budget_neverSaysLessThanNothingWasSpent_whenMoreCameBack() {
        save("MONTH", 1, limit(GROCERIES, "500"));
        add(account, INBOUND, "30", "2026-12-08", GROCERIES);

        assertThat(service.budget(userId, null, "PLN").limits().getFirst().spent()).isEqualTo("0.00");
    }

    @Test
    void budget_tellsWhatIsUsuallyStillSpent_fromTheSameDayInThePeriodsBefore() {
        save("MONTH", 1, limit(GROCERIES, "500"), limit(HOUSING, "2000"), limit(EATING_OUT, "100"));
        spend("5", "2026-08-01", GROCERIES);
        for (String month : List.of("2026-09", "2026-10", "2026-11")) {
            spend("2000", month + "-01", HOUSING);
            spend("50", month + "-10", GROCERIES);
        }
        //Today is the 10th, so only what came after it is still to come
        spend("300", "2026-10-11", GROCERIES);
        spend("90", "2026-11-30", GROCERIES);
        spend("2000", "2026-12-01", HOUSING);

        List<BudgetLimitResponseDTO> limits = service.budget(userId, null, "PLN").limits();

        //Nothing in September, 300 in October and 90 in November
        assertThat(of(limits, GROCERIES).usuallyLeft()).isEqualTo("130.00");
        assertThat(of(limits, HOUSING).usuallyLeft()).isEqualTo("0.00");
        //Nothing is ever spent on it
        assertThat(of(limits, EATING_OUT).usuallyLeft()).isEqualTo("0.00");
        //Over, so nothing comes any more
        assertThat(of(service.budget(userId, day("2026-10-15"), "PLN").limits(), GROCERIES))
                .isEqualTo(new BudgetLimitResponseDTO(idOf(GROCERIES).toString(), "500.00", "350.00", "0.00"));
    }

    @Test
    void budget_doesNotKnowWhatIsUsual_whenThePeriodBeforeIsntKnownInFull() {
        save("MONTH", 1, limit(GROCERIES, "500"));
        spend("70", "2026-11-20", GROCERIES);

        assertThat(service.budget(userId, null, "PLN").limits().getFirst().usuallyLeft()).isNull();
    }

    @Test
    void budget_isByTheWeek_whenChosen() {
        save("WEEK", 7, limit(GROCERIES, "200"));
        spend("20", "2026-12-06", GROCERIES);
        spend("99", "2026-12-05", GROCERIES);

        BudgetResponseDTO budget = service.budget(userId, null, "PLN");

        assertThat(budget.from()).isEqualTo("2026-12-06");
        assertThat(budget.to()).isEqualTo("2026-12-12");
        assertThat(budget.limits().getFirst().spent()).isEqualTo("20.00");
    }

    @Test
    void budget_convertsLimits_andLeavesThemUnknownWithoutARate() {
        save("MONTH", 1, limit(GROCERIES, "400"));
        when(ratesClient.since(any())).thenReturn(new Rates(List.of(
                new Rates.Rate("EUR", day("2026-11-01"), new BigDecimal("4.00")))));
        spend("20", "2026-12-06", GROCERIES);

        BudgetLimitResponseDTO inEuro = service.budget(userId, null, "EUR").limits().getFirst();
        assertThat(inEuro.limit()).isEqualTo("100.00");
        assertThat(inEuro.spent()).isEqualTo("5.00");

        when(ratesClient.since(any())).thenReturn(Rates.none());
        BudgetLimitResponseDTO unknown = service.budget(userId, null, "EUR").limits().getFirst();
        assertThat(unknown.limit()).isNull();
        assertThat(unknown.spent()).isNull();
    }

    @Test
    void save_replacesEverything() {
        save("MONTH", 1, limit(GROCERIES, "400"), limit(HOUSING, "10"));

        save("WEEK", 1, limit(GROCERIES, "90"), limit(EATING_OUT, "0"));

        BudgetResponseDTO budget = service.budget(userId, null, "PLN");
        assertThat(budget.period()).isEqualTo("WEEK");
        assertThat(budget.limits()).extracting(BudgetLimitResponseDTO::categoryId, BudgetLimitResponseDTO::limit)
                .containsExactlyInAnyOrder(tuple(idOf(GROCERIES).toString(), "90.00"), tuple(idOf(EATING_OUT).toString(), "0.00"));
        assertThat(service.budget(UUID.randomUUID(), null, "PLN").limits()).isEmpty();
    }

    @Test
    void save_refusesWhatCantHaveALimit() {
        Category theirs = new Category();
        theirs.setUserId(UUID.randomUUID());
        theirs.setName("Theirs");
        theirs.setType(CategoryType.DEBIT);
        categoryRepository.save(theirs);

        assertThatThrownBy(() -> save("MONTH", 1, limit(SALARY, "5"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> save("MONTH", 1, limit(GROCERIES, "5"), limit(GROCERIES, "6"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> save("WEEK", 8)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> save("MONTH", 1, new Limit(theirs.getId(), BigDecimal.ONE))).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void spending_countsOnlyTheAccountsAsked_withoutPersonalPayments() {
        BankAccount shared = account("PLN");
        add(shared, OUTBOUND, "60", "2026-12-02", GROCERIES);
        add(shared, OUTBOUND, "7", "2026-12-02", null);
        Transaction personal = add(shared, OUTBOUND, "500", "2026-12-03", GROCERIES);
        personal.setHousehold(false);
        transactionRepository.save(personal);
        spend("1000", "2026-12-03", GROCERIES);

        BudgetSpendingResponseDTO spending = service.spending(userId, List.of(shared.getId()), BudgetPeriod.CALENDAR_MONTH,
                day("2026-12-10"), "PLN", true);

        assertThat(spending.categories()).extracting(BudgetSpendingResponseDTO.CategorySpendingResponseDTO::categoryId,
                BudgetSpendingResponseDTO.CategorySpendingResponseDTO::spent)
                .containsExactlyInAnyOrder(tuple(idOf(GROCERIES).toString(), "60.00"), tuple(null, "7.00"));
        assertThatThrownBy(() -> service.spending(UUID.randomUUID(), List.of(shared.getId()), BudgetPeriod.CALENDAR_MONTH,
                day("2026-12-10"), "PLN", true)).isInstanceOf(ResourceNotFoundException.class);
    }

    private BudgetLimitResponseDTO of(List<BudgetLimitResponseDTO> limits, SystemCategory category) {
        return limits.stream().filter(limit -> limit.categoryId().equals(idOf(category).toString())).findFirst().orElseThrow();
    }

    private void save(String period, int startDay, Limit... limits) {
        service.save(userId, new BudgetUpdateDTO(BudgetPeriod.Kind.valueOf(period), startDay, "PLN", List.of(limits)));
    }

    private Limit limit(SystemCategory category, String amount) {
        return new Limit(idOf(category), new BigDecimal(amount));
    }

    private UUID idOf(SystemCategory category) {
        return categoryRepository.findByCode(category.name()).orElseThrow().getId();
    }

    private BankAccount account(String currency) {
        BankAccount created = new BankAccount();
        created.setUserId(userId);
        created.setName("Main");
        created.setCurrency(currency);
        created.setActive(true);
        return accountRepository.save(created);
    }

    private void spend(String amount, String day, SystemCategory category) {
        add(account, OUTBOUND, amount, day, category);
    }

    private Transaction add(BankAccount account, TransactionDirection direction, String amount, String day, SystemCategory category) {
        Transaction transaction = new Transaction();
        transaction.setAccount(account);
        transaction.setUserId(userId);
        transaction.setAmount(new BigDecimal(amount));
        transaction.setDirection(direction);
        transaction.setCurrency(account.getCurrency());
        transaction.setBookingDate(day(day));
        transaction.setCategory(category == null ? null : categoryRepository.findByCode(category.name()).orElseThrow());
        transaction.setCategorizationStatus(CategorizationStatus.MANUAL);
        return transactionRepository.save(transaction);
    }

    private static LocalDate day(String day) {
        return LocalDate.parse(day);
    }
}
