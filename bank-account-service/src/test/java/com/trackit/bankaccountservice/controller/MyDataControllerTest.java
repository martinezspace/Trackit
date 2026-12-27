package com.trackit.bankaccountservice.controller;

import com.trackit.bankaccountservice.service.MyDataService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(MyDataController.class)
class MyDataControllerTest {

    private static final UUID USER = UUID.randomUUID();

    @Autowired private MockMvc mockMvc;
    @MockitoBean private MyDataService service;

    @Test
    void export_returnsTheUsersRows() throws Exception {
        when(service.export(USER)).thenReturn(Map.of("accounts", List.of(Map.of("name", "Everyday"))));

        mockMvc.perform(get("/api/my-data").header("X-User-Id", USER))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accounts[0].name").value("Everyday"));
    }

    @Test
    void delete_returns204() throws Exception {
        mockMvc.perform(delete("/api/my-data").header("X-User-Id", USER)).andExpect(status().isNoContent());

        verify(service).deleteAll(USER);
    }
}
