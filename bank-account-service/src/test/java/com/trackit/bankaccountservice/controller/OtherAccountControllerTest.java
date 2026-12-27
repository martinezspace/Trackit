package com.trackit.bankaccountservice.controller;

import com.trackit.bankaccountservice.dto.OtherAccountResponseDTO;
import com.trackit.bankaccountservice.model.OtherAccountAnswer;
import com.trackit.bankaccountservice.summary.OtherAccountsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OtherAccountController.class)
class OtherAccountControllerTest {

    private static final UUID USER = UUID.randomUUID();

    @Autowired private MockMvc mockMvc;
    @MockitoBean private OtherAccountsService service;

    @Test
    void find_returnsTheAccounts() throws Exception {
        when(service.find(USER)).thenReturn(List.of(new OtherAccountResponseDTO("123", "MINE", null, null, "ING", 2,
                "2026-01-01", "2026-02-01", List.of(new OtherAccountResponseDTO.MovedResponseDTO("PLN", "10.00", "0.00")))));

        mockMvc.perform(get("/api/other-accounts").header("X-User-Id", USER)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].bank").value("ING")).andExpect(jsonPath("$[0].moved[0].sent").value("10.00"));
    }

    @Test
    void answer_isSaved() throws Exception {
        mockMvc.perform(post("/api/other-accounts/answers").header("X-User-Id", USER).contentType(MediaType.APPLICATION_JSON)
                .content("{\"number\": \"123\", \"answer\": \"NOT_MINE\"}")).andExpect(status().isNoContent());

        verify(service).answer(USER, "123", OtherAccountAnswer.NOT_MINE);
    }

    @Test
    void answer_needsANumber() throws Exception {
        mockMvc.perform(post("/api/other-accounts/answers").header("X-User-Id", USER).contentType(MediaType.APPLICATION_JSON)
                .content("{\"answer\": \"MINE\"}")).andExpect(status().isUnprocessableEntity());
    }
}
