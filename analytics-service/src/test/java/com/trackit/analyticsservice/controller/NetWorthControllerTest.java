package com.trackit.analyticsservice.controller;

import com.trackit.analyticsservice.dto.response.NetWorthResponseDTO;
import com.trackit.analyticsservice.exception.ResourceNotFoundException;
import com.trackit.analyticsservice.service.NetWorthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NetWorthController.class)
class NetWorthControllerTest {

    private static final String URL = "/api/analytics/net-worth";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NetWorthService netWorthService;

    private final UUID userId = UUID.randomUUID();

    @Test
    void getNetWorth_returnsWholeHistoryInPln_byDefault() throws Exception {
        NetWorthResponseDTO.DayDTO day = new NetWorthResponseDTO.DayDTO();
        day.setNetWorth("800.00");
        NetWorthResponseDTO response = new NetWorthResponseDTO();
        response.setCurrency("PLN");
        response.setDays(List.of(day));
        when(netWorthService.getNetWorth(userId, null, null, "PLN", null)).thenReturn(response);

        mockMvc.perform(get(URL).header("X-User-Id", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("PLN"))
                .andExpect(jsonPath("$.days[0].netWorth").value("800.00"));
    }

    @Test
    void getNetWorth_passesFiltersOn() throws Exception {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        mockMvc.perform(get(URL).header("X-User-Id", userId).param("from", "2026-01-01").param("to", "2026-01-31")
                        .param("currency", "EUR").param("accountIds", first + "," + second))
                .andExpect(status().isOk());

        verify(netWorthService).getNetWorth(userId, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), "EUR",
                Set.of(first, second));
    }

    @Test
    void getNetWorth_returns400_whenRequestIsWrong() throws Exception {
        when(netWorthService.getNetWorth(any(), any(), any(), any(), any()))
                .thenThrow(new IllegalArgumentException("'from' must not be after 'to'"));

        mockMvc.perform(get(URL).header("X-User-Id", userId))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("'from' must not be after 'to'"));
    }

    @Test
    void getNetWorth_returns404_whenAccountIsNotFound() throws Exception {
        when(netWorthService.getNetWorth(any(), any(), any(), any(), any()))
                .thenThrow(new ResourceNotFoundException("Account not found"));

        mockMvc.perform(get(URL).header("X-User-Id", userId)).andExpect(status().isNotFound());
    }
}
