package com.trackit.investmentservice.controller;

import com.trackit.investmentservice.dto.DailyValueResponseDTO;
import com.trackit.investmentservice.service.AccountHistoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AccountHistoryController.class)
class AccountHistoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AccountHistoryService accountHistoryService;

    private final UUID accountId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @Test
    void getDailyValues_returnsWholeHistory_whenNoDatesAreGiven() throws Exception {
        DailyValueResponseDTO day = new DailyValueResponseDTO();
        day.setDate("2026-01-05");
        when(accountHistoryService.getDailyValues(accountId, userId, null, null)).thenReturn(List.of(day));

        mockMvc.perform(get("/api/account-history").param("accountId", accountId.toString())
                        .header("X-User-Id", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].date").value("2026-01-05"));
    }

    @Test
    void getDailyValues_passesDatesOn() throws Exception {
        when(accountHistoryService.getDailyValues(accountId, userId, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31)))
                .thenReturn(List.of(new DailyValueResponseDTO()));

        mockMvc.perform(get("/api/account-history").param("accountId", accountId.toString())
                        .param("from", "2026-01-01").param("to", "2026-01-31").header("X-User-Id", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }
}
