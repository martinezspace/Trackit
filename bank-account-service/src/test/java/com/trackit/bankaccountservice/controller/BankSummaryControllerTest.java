package com.trackit.bankaccountservice.controller;

import com.trackit.bankaccountservice.dto.BankSummaryResponseDTO;
import com.trackit.bankaccountservice.dto.SpendingDaysResponseDTO;
import com.trackit.bankaccountservice.dto.SpendingDaysResponseDTO.SpendingDayResponseDTO;
import com.trackit.bankaccountservice.exception.GlobalExceptionHandler;
import com.trackit.bankaccountservice.summary.BankSummaryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BankSummaryController.class)
@Import(GlobalExceptionHandler.class)
class BankSummaryControllerTest {

    private static final UUID USER = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BankSummaryService service;

    @Test
    void getSummary_passesAccountsPeriodAndCurrencyOn() throws Exception {
        UUID account = UUID.randomUUID();
        BankSummaryResponseDTO summary = new BankSummaryResponseDTO();
        summary.setCurrency("EUR");
        when(service.summary(USER, List.of(account), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31),
                "EUR", false))
                .thenReturn(summary);

        mockMvc.perform(get("/api/bank-summary").header("X-User-Id", USER).param("accountIds", account.toString())
                        .param("from", "2026-01-01").param("to", "2026-12-31").param("currency", "EUR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("EUR"));
    }

    @Test
    void getDays_givesWhatWasSpentUpToEachDay() throws Exception {
        when(service.days(USER, null, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2), "PLN", false))
                .thenReturn(new SpendingDaysResponseDTO("PLN", List.of(new SpendingDayResponseDTO("2026-12-01", "10.00"),
                        new SpendingDayResponseDTO("2026-12-02", null))));

        mockMvc.perform(get("/api/bank-summary/days").header("X-User-Id", USER)
                        .param("from", "2026-12-01").param("to", "2026-12-02").param("currency", "PLN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.days[0].spent").value("10.00"))
                .andExpect(jsonPath("$.days[1].date").value("2026-12-02"));
    }

    @Test
    void getSummary_isRefused_whenTheCurrencyIsNotOneOfTheChoices() throws Exception {
        when(service.summary(eq(USER), any(), any(), any(), eq("GBP"), eq(false)))
                .thenThrow(new IllegalArgumentException("Amounts can be shown in PLN, EUR or USD"));

        mockMvc.perform(get("/api/bank-summary").header("X-User-Id", USER)
                        .param("from", "2026-01-01").param("to", "2026-12-31").param("currency", "GBP"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Amounts can be shown in PLN, EUR or USD"));
    }
}
