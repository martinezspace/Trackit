package com.trackit.bankaccountservice.controller;

import com.trackit.bankaccountservice.budget.BudgetPeriod;
import com.trackit.bankaccountservice.budget.BudgetService;
import com.trackit.bankaccountservice.dto.BudgetResponseDTO;
import com.trackit.bankaccountservice.dto.BudgetUpdateDTO;
import com.trackit.bankaccountservice.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BudgetController.class)
@Import(GlobalExceptionHandler.class)
class BudgetControllerTest {

    private static final UUID USER = UUID.randomUUID();
    private static final UUID CATEGORY = UUID.randomUUID();

    @Autowired private MockMvc mockMvc;
    @MockitoBean private BudgetService service;

    @Test
    void getBudget_isTodays_withoutADay() throws Exception {
        when(service.budget(USER, null, "PLN"))
                .thenReturn(new BudgetResponseDTO("MONTH", 1, "2026-12-01", "2026-12-31", "PLN", List.of()));

        mockMvc.perform(get("/api/budget").header("X-User-Id", USER).param("currency", "PLN"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.to").value("2026-12-31"));
    }

    @Test
    void saveBudget_passesTheLimitsOn() throws Exception {
        save("120.50").andExpect(status().isNoContent());

        verify(service).save(USER, new BudgetUpdateDTO(BudgetPeriod.Kind.WEEK, 1, "PLN",
                List.of(new BudgetUpdateDTO.Limit(CATEGORY, new BigDecimal("120.50")))));
    }

    @Test
    void saveBudget_isRefused_whenALimitIsBelowZero() throws Exception {
        save("-1").andExpect(status().isUnprocessableContent());

        verify(service, never()).save(any(), any());
    }

    @Test
    void getSpending_readsTheOtherBudgetsPeriod() throws Exception {
        mockMvc.perform(get("/api/budget/spending").header("X-User-Id", USER).param("accountIds", CATEGORY.toString())
                .param("period", "MONTH").param("startDay", "10").param("on", "2026-12-15").param("currency", "EUR")
                .param("withoutPersonal", "true")).andExpect(status().isOk());

        verify(service).spending(USER, List.of(CATEGORY), new BudgetPeriod(BudgetPeriod.Kind.MONTH, 10),
                LocalDate.of(2026, 12, 15), "EUR", true);
    }

    private org.springframework.test.web.servlet.ResultActions save(String amount) throws Exception {
        return mockMvc.perform(put("/api/budget").header("X-User-Id", USER).contentType(MediaType.APPLICATION_JSON).content("""
                {"period":"WEEK","startDay":1,"currency":"PLN","limits":[{"categoryId":"%s","amount":"%s"}]}"""
                .formatted(CATEGORY, amount)));
    }
}
