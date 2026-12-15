package com.trackit.investmentservice.controller;

import com.trackit.investmentservice.dto.AccountFlowResponseDTO;
import com.trackit.investmentservice.service.AccountFlowService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AccountFlowController.class)
class AccountFlowControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AccountFlowService accountFlowService;

    @Test
    void getFlows_returnsDays() throws Exception {
        UUID accountId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        AccountFlowResponseDTO day = new AccountFlowResponseDTO();
        day.setDeposits("100.00");
        when(accountFlowService.getFlows(accountId, userId)).thenReturn(List.of(day));

        mockMvc.perform(get("/api/account-flows").param("accountId", accountId.toString()).header("X-User-Id", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].deposits").value("100.00"));
    }
}
