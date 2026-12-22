package com.trackit.bankaccountservice.controller;

import com.trackit.bankaccountservice.dto.PagedResponseDTO;
import com.trackit.bankaccountservice.dto.SyncLogResponseDTO;
import com.trackit.bankaccountservice.exception.GlobalExceptionHandler;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.service.SyncLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SyncLogController.class)
@Import(GlobalExceptionHandler.class)
public class SyncLogControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SyncLogService syncService;

    private UUID userId;
    private UUID connectionId;
    private UUID syncLogId;
    private SyncLogResponseDTO testResponseDTO;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        connectionId = UUID.randomUUID();
        syncLogId = UUID.randomUUID();

        testResponseDTO = new SyncLogResponseDTO();
        testResponseDTO.setId(syncLogId.toString());
        testResponseDTO.setStatus("RUNNING");
        testResponseDTO.setTrigger("MANUAL");
    }

    @Test
    public void getSyncLogs_returns200_forTheOwner() throws Exception {
        when(syncService.getSyncLogsForConnection(eq(connectionId), eq(userId), any()))
                .thenReturn(PagedResponseDTO.from(new PageImpl<>(List.of(testResponseDTO))));

        mockMvc.perform(get("/api/bank-connections/{connectionId}/syncs", connectionId)
                        .header("X-User-Id", userId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].status").value("RUNNING"));
    }

    @Test
    public void getSyncLogs_returns404_whenTheConnectionIsSomeoneElses() throws Exception {
        when(syncService.getSyncLogsForConnection(any(), any(), any()))
                .thenThrow(new ResourceNotFoundException("Connection not found"));

        mockMvc.perform(get("/api/bank-connections/{connectionId}/syncs", connectionId)
                        .header("X-User-Id", userId.toString()))
                .andExpect(status().isNotFound());
    }

    //Only BankSyncService writes the log, because completing a sync moves the day the next one starts from
    @Test
    public void syncLogs_cannotBeChangedFromOutside() throws Exception {
        mockMvc.perform(post("/api/bank-connections/{connectionId}/syncs", connectionId)
                        .header("X-User-Id", userId.toString()))
                .andExpect(status().isMethodNotAllowed());
        for (String change : List.of("complete", "fail")) {
            mockMvc.perform(patch("/api/bank-connections/{connectionId}/syncs/{syncLogId}/" + change, connectionId, syncLogId)
                            .param("error", "timeout"))
                    .andExpect(status().isNotFound());
        }
    }
}
