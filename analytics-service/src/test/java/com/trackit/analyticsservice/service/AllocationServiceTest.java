package com.trackit.analyticsservice.service;

import com.trackit.analyticsservice.dto.response.AllocationResponseDTO;
import com.trackit.analyticsservice.dto.response.AllocationResponseDTO.ItemDTO;
import com.trackit.analyticsservice.model.Account;
import com.trackit.analyticsservice.model.AccountSource;
import com.trackit.analyticsservice.model.Allocation;
import com.trackit.analyticsservice.model.DailyValue;
import com.trackit.analyticsservice.model.FxRate;
import com.trackit.analyticsservice.repository.FxRateRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@ChartTest
@Import(AllocationService.class)
class AllocationServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 1, 10);

    @Autowired
    private AllocationService allocationService;
    @Autowired
    private SnapshotStore snapshotStore;
    @Autowired
    private FxRateRepository fxRateRepository;

    private final UUID userId = UUID.randomUUID();
    private final List<Account> accounts = new ArrayList<>();
    private final List<DailyValue> values = new ArrayList<>();
    private final List<Allocation> allocations = new ArrayList<>();

    //N8: these used to be added together as if they were the same currency
    @Test
    void getAllocation_comparesEverythingInOneCurrency() {
        fxRateRepository.saveNew(List.of(new FxRate("EUR", TODAY, new BigDecimal("4.00"))));
        UUID pln = account("PLN", false);
        UUID eur = account("EUR", false);
        hold(pln, "Share", "100.00");
        hold(eur, "Fund", "70.00");
        allocations.add(Allocation.cash(eur, "EUR", new BigDecimal("5.00")));

        AllocationResponseDTO allocation = allocation();

        assertThat(allocation.getTotal()).isEqualTo("400.00");
        assertThat(allocation.getItems()).extracting(ItemDTO::getName).containsExactly("Fund", "Share", null);
        assertThat(allocation.getItems()).extracting(ItemDTO::getType).containsExactly("STOCK", "STOCK", "CASH");
        assertThat(allocation.getItems()).extracting(ItemDTO::getValue).containsExactly("280.00", "100.00", "20.00");
        assertThat(allocation.getItems()).extracting(ItemDTO::getPercent).containsExactly("70.00", "25.00", "5.00");
    }

    @Test
    void getAllocation_hasNoPercentages_whenOneValueIsUnknown() {
        UUID account = account("PLN", false);
        hold(account, "Known", "100.00");
        hold(account, "Unknown", null);

        AllocationResponseDTO allocation = allocation();

        assertThat(allocation.getTotal()).isNull();
        assertThat(allocation.getItems()).extracting(ItemDTO::getValue).containsExactly("100.00", null);
        assertThat(allocation.getItems()).extracting(ItemDTO::getPercent).containsOnlyNulls();
    }

    @Test
    void getAllocation_leavesOutClosedAccounts() {
        hold(account("PLN", true), "Closed", "100.00");
        hold(account("PLN", false), "Open", "50.00");

        assertThat(allocation().getItems()).singleElement().extracting(ItemDTO::getName).isEqualTo("Open");
    }

    @Test
    void getAllocation_isEmpty_whenNothingIsHeld() {
        assertThat(allocation().getItems()).isEmpty();
        assertThat(allocation().getTotal()).isEqualTo("0.00");
    }

    private AllocationResponseDTO allocation() {
        snapshotStore.replaceInvestments(userId, accounts, values, List.of(), allocations);
        return allocationService.getAllocation(userId, "PLN", null);
    }

    private UUID account(String currency, boolean closed) {
        UUID id = UUID.randomUUID();
        accounts.add(new Account(id, userId, AccountSource.INVESTMENT, "IKE", "Broker", currency, closed));
        values.add(new DailyValue(id, TODAY, BigDecimal.ONE));
        return id;
    }

    private void hold(UUID account, String name, String value) {
        allocations.add(new Allocation(account, UUID.randomUUID(), name, "STOCK", null, "USD", TODAY,
                value == null ? null : new BigDecimal(value)));
    }
}
