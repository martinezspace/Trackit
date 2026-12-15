package com.trackit.analyticsservice.controller;

import com.trackit.analyticsservice.dto.response.AllocationResponseDTO;
import com.trackit.analyticsservice.dto.response.CashflowResponseDTO;
import com.trackit.analyticsservice.dto.response.CategorySpendingResponseDTO;
import com.trackit.analyticsservice.dto.response.MonthlyInvestmentsResponseDTO;
import com.trackit.analyticsservice.exception.SourceUnavailableException;
import com.trackit.analyticsservice.service.AllocationService;
import com.trackit.analyticsservice.service.CashflowService;
import com.trackit.analyticsservice.service.InvestmentFlowService;
import com.trackit.analyticsservice.service.SyncService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.YearMonth;
import java.util.Set;
import java.util.UUID;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({CashflowController.class, CategorySpendingController.class, MonthlyInvestmentController.class,
        AllocationController.class, SyncController.class})
class ChartControllersTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CashflowService cashflowService;
    @MockitoBean
    private InvestmentFlowService investmentFlowService;
    @MockitoBean
    private AllocationService allocationService;
    @MockitoBean
    private SyncService syncService;

    private final UUID userId = UUID.randomUUID();

    @Test
    void getCashflow_passesFiltersOn() throws Exception {
        UUID accountId = UUID.randomUUID();
        CashflowResponseDTO response = new CashflowResponseDTO();
        response.setCurrency("EUR");
        when(cashflowService.getCashflow(userId, YearMonth.of(2026, 1), YearMonth.of(2026, 12), "EUR", Set.of(accountId)))
                .thenReturn(response);

        mockMvc.perform(get("/api/analytics/cashflow").header("X-User-Id", userId).param("from", "2026-01")
                        .param("to", "2026-12").param("currency", "EUR").param("accountIds", accountId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("EUR"));
    }

    @Test
    void getCashflow_returns400_whenMonthIsWrong() throws Exception {
        mockMvc.perform(get("/api/analytics/cashflow").header("X-User-Id", userId).param("from", "January"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void everyChart_coversEverythingInPln_byDefault() throws Exception {
        CategorySpendingResponseDTO categories = new CategorySpendingResponseDTO();
        categories.setCurrency("categories");
        when(cashflowService.getCategorySpending(userId, null, null, "PLN", null)).thenReturn(categories);
        MonthlyInvestmentsResponseDTO investments = new MonthlyInvestmentsResponseDTO();
        investments.setCurrency("investments");
        when(investmentFlowService.getMonths(userId, null, null, "PLN", null)).thenReturn(investments);
        AllocationResponseDTO allocation = new AllocationResponseDTO();
        allocation.setCurrency("allocation");
        when(allocationService.getAllocation(userId, "PLN", null)).thenReturn(allocation);

        mockMvc.perform(get("/api/analytics/category-spending").header("X-User-Id", userId))
                .andExpect(jsonPath("$.currency").value("categories"));
        mockMvc.perform(get("/api/analytics/monthly-investments").header("X-User-Id", userId))
                .andExpect(jsonPath("$.currency").value("investments"));
        mockMvc.perform(get("/api/analytics/allocation").header("X-User-Id", userId))
                .andExpect(jsonPath("$.currency").value("allocation"));
    }

    @Test
    void sync_returns204() throws Exception {
        mockMvc.perform(post("/api/analytics/sync").header("X-User-Id", userId)).andExpect(status().isNoContent());
        verify(syncService).sync(userId);
    }

    @Test
    void sync_returns502_whenAServiceIsDown() throws Exception {
        doThrow(new SourceUnavailableException("Could not refresh: investments")).when(syncService).sync(userId);

        mockMvc.perform(post("/api/analytics/sync").header("X-User-Id", userId))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.error").value("Could not refresh: investments"));
    }
}
