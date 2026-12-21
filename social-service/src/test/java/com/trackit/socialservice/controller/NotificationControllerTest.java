package com.trackit.socialservice.controller;

import com.trackit.socialservice.dto.NotificationCommentResponseDTO;
import com.trackit.socialservice.dto.NotificationResponseDTO;
import com.trackit.socialservice.dto.NotificationsResponseDTO;
import com.trackit.socialservice.dto.PersonResponseDTO;
import com.trackit.socialservice.exception.GlobalExceptionHandler;
import com.trackit.socialservice.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotificationController.class)
@Import(GlobalExceptionHandler.class)
class NotificationControllerTest {

    private static final String AT = "2026-12-21T10:00:00Z";

    @Autowired private MockMvc mockMvc;
    @MockitoBean private NotificationService notifications;

    private final UUID me = UUID.randomUUID();

    @Test
    void notifications_listsAPage() throws Exception {
        PersonResponseDTO ola = new PersonResponseDTO(UUID.randomUUID().toString(), "ola", "Ola", null, "2026-01-10",
                "NONE", true, false, "NONE");
        when(notifications.notifications(me, AT)).thenReturn(new NotificationsResponseDTO(
                List.of(new NotificationResponseDTO("c", "COMMENT", AT, ola,
                        new NotificationCommentResponseDTO("c", "Good call.", "p", "ASML", true))), null, AT));

        mockMvc.perform(get("/api/notifications").param("before", AT).header("X-User-Id", me.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notifications[0].person.handle").value("ola"))
                .andExpect(jsonPath("$.notifications[0].comment.instrumentName").value("ASML"))
                .andExpect(jsonPath("$.older").value(AT));
    }

    @Test
    void countNew_saysHowMany() throws Exception {
        when(notifications.countNew(me)).thenReturn(3);

        mockMvc.perform(get("/api/notifications/new").header("X-User-Id", me.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(3));
    }

    @Test
    void markSeen_returns204_or400WhenItIsntATime() throws Exception {
        doThrow(new IllegalArgumentException("The request can't be read")).when(notifications).markSeen(me, "soon");

        mockMvc.perform(put("/api/notifications/seen").header("X-User-Id", me.toString())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"until\":\"" + AT + "\"}"))
                .andExpect(status().isNoContent());
        verify(notifications).markSeen(me, AT);
        mockMvc.perform(put("/api/notifications/seen").header("X-User-Id", me.toString())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"until\":\"soon\"}"))
                .andExpect(status().isBadRequest());
    }
}
