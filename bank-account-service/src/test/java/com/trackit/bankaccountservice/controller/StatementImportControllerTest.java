package com.trackit.bankaccountservice.controller;

import com.trackit.bankaccountservice.dto.StatementImportResponseDTO;
import com.trackit.bankaccountservice.exception.GlobalExceptionHandler;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.model.StatementFormat;
import com.trackit.bankaccountservice.statement.StatementImportService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(StatementImportController.class)
@Import(GlobalExceptionHandler.class)
class StatementImportControllerTest {

    private static final UUID USER = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private StatementImportService importService;

    @Test
    void importStatement_returns200WithTheResult() throws Exception {
        StatementImportResponseDTO result = new StatementImportResponseDTO();
        result.setStatus("COMPLETED");
        result.setNewCount(3);
        when(importService.importStatement(eq(USER), eq(StatementFormat.ERSTE_CSV), eq("historia.csv"), any()))
                .thenReturn(result);

        mockMvc.perform(multipart("/api/bank-imports")
                        .file(new MockMultipartFile("file", "historia.csv", "text/csv", "x".getBytes()))
                        .param("format", "ERSTE_CSV")
                        .header("X-User-Id", USER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newCount").value(3));
    }

    @Test
    void importStatement_returns400_whenTheFileIsEmpty() throws Exception {
        mockMvc.perform(multipart("/api/bank-imports")
                        .file(new MockMultipartFile("file", "historia.csv", "text/csv", new byte[0]))
                        .param("format", "ERSTE_CSV")
                        .header("X-User-Id", USER))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("The file is empty"));
        verifyNoInteractions(importService);
    }

    @Test
    void getImports_returnsTheList() throws Exception {
        when(importService.getImports(USER, null)).thenReturn(List.of(new StatementImportResponseDTO()));

        mockMvc.perform(get("/api/bank-imports").header("X-User-Id", USER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void getIssues_returns404_forAnotherUsersImport() throws Exception {
        UUID batch = UUID.randomUUID();
        when(importService.getIssues(USER, batch)).thenThrow(new ResourceNotFoundException("Import not found: " + batch));

        mockMvc.perform(get("/api/bank-imports/{id}/issues", batch).header("X-User-Id", USER))
                .andExpect(status().isNotFound());
    }
}
