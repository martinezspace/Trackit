package com.trackit.socialservice.controller;

import com.trackit.socialservice.client.MyDataClient;
import com.trackit.socialservice.exception.UnavailableException;
import com.trackit.socialservice.service.MyDataService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MyDataController.class)
class MyDataControllerTest {

    private static final UUID USER = UUID.randomUUID();

    @Autowired private MockMvc mockMvc;
    @MockitoBean private MyDataService service;

    @Test
    void export_isADownloadNobodyKeepsACopyOf() throws Exception {
        when(service.export(USER)).thenReturn(new byte[]{1, 2});

        mockMvc.perform(get("/api/my-data").header("X-User-Id", USER))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/zip"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"trackit.zip\""))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().bytes(new byte[]{1, 2}));
    }

    @Test
    void export_returns502WithTheReason_whenAServiceIsAway() throws Exception {
        when(service.export(USER)).thenThrow(new UnavailableException(MyDataClient.NOT_COLLECTED));

        mockMvc.perform(get("/api/my-data").header("X-User-Id", USER))
                .andExpect(status().isBadGateway()).andExpect(jsonPath("$.detail").value(MyDataClient.NOT_COLLECTED));
    }

    @Test
    void delete_returns204() throws Exception {
        mockMvc.perform(delete("/api/my-data").header("X-User-Id", USER)).andExpect(status().isNoContent());

        verify(service).delete(USER);
    }

    @Test
    void delete_returns400WithTheReason_whileAnImportRuns() throws Exception {
        doThrow(new IllegalStateException("An import is still running. Wait for it or stop it first.")).when(service).delete(USER);

        mockMvc.perform(delete("/api/my-data").header("X-User-Id", USER)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("An import is still running. Wait for it or stop it first."));
    }
}
