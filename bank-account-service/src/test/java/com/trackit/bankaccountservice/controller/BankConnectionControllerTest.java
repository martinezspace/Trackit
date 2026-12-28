package com.trackit.bankaccountservice.controller;

import com.trackit.bankaccountservice.connection.BankConnectionService;
import com.trackit.bankaccountservice.connection.BankingUnavailableException;
import com.trackit.bankaccountservice.connection.ProviderException;
import com.trackit.bankaccountservice.dto.BankConnectionResponseDTO;
import com.trackit.bankaccountservice.dto.ConnectResponseDTO;
import com.trackit.bankaccountservice.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BankConnectionController.class)
@Import(GlobalExceptionHandler.class)
class BankConnectionControllerTest {

    private static final UUID USER = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BankConnectionService connectionService;

    @Test
    void connect_returnsTheBanksAddress() throws Exception {
        when(connectionService.start(USER, "Mock ASPSP", "PL")).thenReturn(new ConnectResponseDTO("c-1", "https://bank.example"));

        mockMvc.perform(post("/api/bank-connections").header("X-User-Id", USER)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"bankName\": \"Mock ASPSP\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("https://bank.example"));
    }

    @Test
    void finish_returns400WithTheReason_whenTheStateIsntTheUsers() throws Exception {
        when(connectionService.finish(USER, "s-1", "code", null))
                .thenThrow(new IllegalArgumentException("This answer from the bank doesn't belong to a connection you started"));

        mockMvc.perform(post("/api/bank-connections/finish").header("X-User-Id", USER)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"state\": \"s-1\", \"code\": \"code\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("This answer from the bank doesn't belong to a connection you started"));
    }

    @Test
    void finish_returns502_whenTheBankRefuses() throws Exception {
        when(connectionService.finish(USER, "s-1", "code", null))
                .thenThrow(new ProviderException("The bank's answer can't be used anymore. Connect the bank again.", false));

        mockMvc.perform(post("/api/bank-connections/finish").header("X-User-Id", USER)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"state\": \"s-1\", \"code\": \"code\"}"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.detail").value("The bank's answer can't be used anymore. Connect the bank again."));
    }

    @Test
    void banks_returns503_whenConnectingIsntSetUp() throws Exception {
        when(connectionService.banks(USER, "PL")).thenThrow(new BankingUnavailableException());

        mockMvc.perform(get("/api/bank-connections/banks").header("X-User-Id", USER))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("Connecting a bank isn't set up on this server"));
    }

    @Test
    void banks_returns403_whenConnectingIsntOpenToTheUser() throws Exception {
        when(connectionService.banks(USER, "PL")).thenThrow(new com.trackit.bankaccountservice.connection.ConnectingNotOpenException());

        mockMvc.perform(get("/api/bank-connections/banks").header("X-User-Id", USER))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Connecting a bank isn't open to everyone yet"));
    }

    @Test
    void sync_returnsTheConnection() throws Exception {
        UUID id = UUID.randomUUID();
        BankConnectionResponseDTO synced = new BankConnectionResponseDTO();
        synced.setStatus("ACTIVE");
        when(connectionService.sync(USER, id)).thenReturn(synced);

        mockMvc.perform(post("/api/bank-connections/{id}/sync", id).header("X-User-Id", USER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void disconnect_returns204() throws Exception {
        UUID id = UUID.randomUUID();

        mockMvc.perform(delete("/api/bank-connections/{id}", id).header("X-User-Id", USER))
                .andExpect(status().isNoContent());
        verify(connectionService).disconnect(USER, id);
    }
}
