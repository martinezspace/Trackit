package com.trackit.analyticsservice.service;

import com.trackit.analyticsservice.dto.response.CashflowResponseDTO;
import com.trackit.analyticsservice.dto.response.CategorySpendingResponseDTO;
import com.trackit.analyticsservice.dto.response.CategorySpendingResponseDTO.CategoryDTO;
import com.trackit.analyticsservice.exception.ResourceNotFoundException;
import com.trackit.analyticsservice.model.Account;
import com.trackit.analyticsservice.model.AccountSource;
import com.trackit.analyticsservice.model.CashflowEntry;
import com.trackit.analyticsservice.model.FxRate;
import com.trackit.analyticsservice.repository.FxRateRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ChartTest
@Import(CashflowService.class)
class CashflowServiceTest {

    private static final UUID FOOD = UUID.randomUUID();
    private static final UUID RENT = UUID.randomUUID();

    @Autowired
    private CashflowService cashflowService;
    @Autowired
    private SnapshotStore snapshotStore;
    @Autowired
    private FxRateRepository fxRateRepository;

    private final UUID userId = UUID.randomUUID();
    private final UUID first = UUID.randomUUID();
    private final UUID second = UUID.randomUUID();
    private final List<CashflowEntry> entries = new ArrayList<>();

    @Test
    void getCashflow_addsUpEachMonth_withoutGaps() {
        income(first, "2026-01-10", "5000");
        spending(first, "2026-01-12", "100", FOOD, "PLN");
        spending(second, "2026-01-20", "50", null, "PLN");
        spending(first, "2026-03-01", "70", FOOD, "PLN");

        List<CashflowResponseDTO.MonthDTO> months = cashflow("PLN").getMonths();

        assertThat(months).extracting(CashflowResponseDTO.MonthDTO::getMonth)
                .containsExactly("2026-01", "2026-02", "2026-03");
        assertThat(months).extracting(CashflowResponseDTO.MonthDTO::getIncome).containsExactly("5000.00", "0.00", "0.00");
        assertThat(months).extracting(CashflowResponseDTO.MonthDTO::getSpending).containsExactly("150.00", "0.00", "70.00");
        assertThat(months).extracting(CashflowResponseDTO.MonthDTO::getNet).containsExactly("4850.00", "0.00", "-70.00");
        assertThat(months).extracting(CashflowResponseDTO.MonthDTO::getTransactionCount).containsExactly(3, 0, 1);
    }

    //N8: these used to be added together as if they were the same currency
    @Test
    void getCashflow_convertsEachDayWithItsOwnRate() {
        rate("EUR", "2026-01-01", "4.00");
        rate("EUR", "2026-01-15", "5.00");
        spending(first, "2026-01-10", "10", FOOD, "EUR");
        spending(first, "2026-01-20", "10", FOOD, "EUR");
        spending(first, "2026-01-20", "10", FOOD, "PLN");

        assertThat(cashflow("PLN").getMonths()).singleElement()
                .extracting(CashflowResponseDTO.MonthDTO::getSpending).isEqualTo("100.00");
        assertThat(cashflow("EUR").getMonths()).singleElement()
                .extracting(CashflowResponseDTO.MonthDTO::getSpending).isEqualTo("22.00");
    }

    @Test
    void getCashflow_isUnknown_whenARateIsMissing() {
        income(first, "2026-01-10", "5000");
        spending(first, "2026-01-10", "10", FOOD, "EUR");

        CashflowResponseDTO.MonthDTO month = cashflow("PLN").getMonths().get(0);

        assertThat(month.getIncome()).isEqualTo("5000.00");
        assertThat(month.getSpending()).isNull();
        assertThat(month.getNet()).isNull();
    }

    @Test
    void getCashflow_returnsOnlyTheChosenMonthsAndAccounts() {
        spending(first, "2026-01-10", "1", FOOD, "PLN");
        spending(first, "2026-02-10", "2", FOOD, "PLN");
        spending(second, "2026-02-10", "40", FOOD, "PLN");
        spending(first, "2026-03-10", "8", FOOD, "PLN");
        save();

        CashflowResponseDTO cashflow = cashflowService.getCashflow(
                userId, YearMonth.of(2026, 2), YearMonth.of(2026, 2), "PLN", Set.of(first));

        assertThat(cashflow.getAccounts()).hasSize(1);
        assertThat(cashflow.getMonths()).singleElement()
                .extracting(CashflowResponseDTO.MonthDTO::getSpending).isEqualTo("2.00");
    }

    @Test
    void getCashflow_throwsException_whenRequestIsWrong() {
        save();
        assertThatThrownBy(() -> cashflowService.getCashflow(
                userId, YearMonth.of(2026, 2), YearMonth.of(2026, 1), "PLN", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> cashflowService.getCashflow(UUID.randomUUID(), null, null, "PLN", Set.of(first)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getCategorySpending_groupsByCategory_largestFirst() {
        income(first, "2026-01-01", "9999");
        spending(first, "2026-01-10", "30", FOOD, "PLN");
        spending(second, "2026-01-11", "40", FOOD, "PLN");
        spending(first, "2026-01-12", "900", RENT, "PLN");
        spending(first, "2026-01-13", "5", null, "PLN");

        CategorySpendingResponseDTO.MonthDTO month = categories().getMonths().get(0);

        assertThat(month.getTotal()).isEqualTo("975.00");
        assertThat(month.getCategories()).extracting(CategoryDTO::getId)
                .containsExactly(RENT.toString(), FOOD.toString(), null);
        assertThat(month.getCategories()).extracting(CategoryDTO::getAmount).containsExactly("900.00", "70.00", "5.00");
        assertThat(month.getCategories()).extracting(CategoryDTO::getTransactionCount).containsExactly(1, 2, 1);
    }

    //N10: the old total used to stay when the last transaction left a category
    @Test
    void getCategorySpending_forgetsACategory_afterItsTransactionsMoved() {
        spending(first, "2026-01-10", "30", FOOD, "PLN");
        categories();
        entries.clear();
        spending(first, "2026-01-10", "30", RENT, "PLN");

        assertThat(categories().getMonths().get(0).getCategories()).extracting(CategoryDTO::getId)
                .containsExactly(RENT.toString());
    }

    private CashflowResponseDTO cashflow(String currency) {
        save();
        return cashflowService.getCashflow(userId, null, null, currency, null);
    }

    private CategorySpendingResponseDTO categories() {
        save();
        return cashflowService.getCategorySpending(userId, null, null, "PLN", null);
    }

    private void save() {
        snapshotStore.replaceBankAccounts(userId, List.of(account(first), account(second)), List.of(), entries);
    }

    private Account account(UUID id) {
        return new Account(id, userId, AccountSource.BANK, "CURRENT", "Bank", "PLN", false);
    }

    private void income(UUID account, String date, String amount) {
        entries.add(new CashflowEntry(account, LocalDate.parse(date), true, null, null, null, "PLN",
                new BigDecimal(amount), 1));
    }

    private void spending(UUID account, String date, String amount, UUID category, String currency) {
        entries.add(new CashflowEntry(account, LocalDate.parse(date), false, category, "Name", "#FFFFFF", currency,
                new BigDecimal(amount), 1));
    }

    private void rate(String currency, String date, String plnRate) {
        fxRateRepository.saveNew(List.of(new FxRate(currency, LocalDate.parse(date), new BigDecimal(plnRate))));
    }
}
