package com.trackit.socialservice.controller;

import com.trackit.socialservice.dto.HouseholdBudgetUpdateDTO;
import com.trackit.socialservice.dto.HouseholdPaymentsResponseDTO;
import com.trackit.socialservice.dto.HouseholdPaymentsResponseDTO.HouseholdPaymentResponseDTO;
import com.trackit.socialservice.exception.GlobalExceptionHandler;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.exception.UnavailableException;
import com.trackit.socialservice.model.HouseholdBudget;
import com.trackit.socialservice.service.HouseholdBudgetService;
import com.trackit.socialservice.service.HouseholdService;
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

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(HouseholdController.class)
@Import(GlobalExceptionHandler.class)
class HouseholdControllerTest {

    private static final LocalDate FROM = LocalDate.of(2026, 12, 1);
    private static final LocalDate TO = LocalDate.of(2026, 12, 31);

    @Autowired private MockMvc mockMvc;
    @MockitoBean private HouseholdService service;
    @MockitoBean private HouseholdBudgetService budgetService;

    private final UUID me = UUID.randomUUID();

    @Test
    void payments_areAskedForWithTheirCategoryAndPage() throws Exception {
        when(service.payments(me, FROM, TO, "GROCERIES", 2)).thenReturn(new HouseholdPaymentsResponseDTO(List.of(
                new HouseholdPaymentResponseDTO("t1", "PARTNER", false, "Lidl", "2026-12-02", "12.50", "PLN",
                        "GROCERIES", null, List.of())), 41));

        mockMvc.perform(get("/api/household/payments?from=2026-12-01&to=2026-12-31&category=GROCERIES&page=2")
                        .header("X-User-Id", me.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(41))
                .andExpect(jsonPath("$.payments[0].paidBy").value("PARTNER"));
    }

    @Test
    void failures_sayWhy() throws Exception {
        when(service.costs(me, FROM, TO, null)).thenThrow(new UnavailableException("Not now"));
        when(service.money(me, null, null, null)).thenThrow(
                new ResourceNotFoundException("You don't share a household"));

        mockMvc.perform(get("/api/household/costs?from=2026-12-01&to=2026-12-31").header("X-User-Id", me.toString()))
                .andExpect(status().isBadGateway()).andExpect(jsonPath("$.detail").value("Not now"));
        mockMvc.perform(get("/api/household/money").header("X-User-Id", me.toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void saveBudget_passesTheLimitsOn() throws Exception {
        mockMvc.perform(put("/api/household/budget").header("X-User-Id", me.toString()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"period":"WEEK","startDay":1,"currency":"PLN","limits":[{"code":"GROCERIES","amount":"200.50"}]}"""))
                .andExpect(status().isNoContent());

        verify(budgetService).save(me, new HouseholdBudgetUpdateDTO(HouseholdBudget.Period.WEEK, 1, "PLN",
                List.of(new HouseholdBudgetUpdateDTO.Limit("GROCERIES", null, new BigDecimal("200.50")))));
    }
}
