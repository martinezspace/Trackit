package com.trackit.bankaccountservice.controller;

import com.trackit.bankaccountservice.dto.GoalRequestDTO;
import com.trackit.bankaccountservice.exception.GlobalExceptionHandler;
import com.trackit.bankaccountservice.goal.GoalService;
import com.trackit.bankaccountservice.model.GoalKind;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GoalController.class)
@Import(GlobalExceptionHandler.class)
class GoalControllerTest {

    private static final UUID USER = UUID.randomUUID();
    private static final UUID GOAL = UUID.randomUUID();
    private static final String JAPAN = """
            {"kind":"NAMED","name":"Japan","target":"9000","currency":"PLN","dueOn":"2027-06-01","saved":"10"}""";

    @Autowired private MockMvc mockMvc;
    @MockitoBean private GoalService service;

    @Test
    void addGoal_passesItOn() throws Exception {
        mockMvc.perform(post("/api/goals").header("X-User-Id", USER).contentType(MediaType.APPLICATION_JSON).content(JAPAN))
                .andExpect(status().isCreated());

        verify(service).add(USER, new GoalRequestDTO(GoalKind.NAMED, "Japan", new BigDecimal("9000"), null, "PLN",
                LocalDate.of(2027, 6, 1), null, null, new BigDecimal("10")));
    }

    @Test
    void addGoal_isRefused_whenTheTargetIsZero() throws Exception {
        mockMvc.perform(post("/api/goals").header("X-User-Id", USER).contentType(MediaType.APPLICATION_JSON)
                .content(JAPAN.replace("9000", "0"))).andExpect(status().isUnprocessableContent());

        verify(service, never()).add(any(), any());
    }

    @Test
    void changeAndRemove_useTheAddress() throws Exception {
        mockMvc.perform(put("/api/goals/" + GOAL).header("X-User-Id", USER).contentType(MediaType.APPLICATION_JSON).content(JAPAN))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/goals/" + GOAL).header("X-User-Id", USER)).andExpect(status().isNoContent());

        verify(service).remove(USER, GOAL);
    }
}
