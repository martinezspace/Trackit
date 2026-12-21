package com.trackit.socialservice.controller;

import com.trackit.socialservice.dto.ProfileResponseDTO;
import com.trackit.socialservice.dto.ProfileUpdateDTO;
import com.trackit.socialservice.dto.SharingResponseDTO;
import com.trackit.socialservice.dto.SharingUpdateDTO;
import com.trackit.socialservice.exception.GlobalExceptionHandler;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.service.ProfileService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ProfileController.class)
@Import(GlobalExceptionHandler.class)
class ProfileControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private ProfileService service;

    private final UUID userId = UUID.randomUUID();
    private final ProfileResponseDTO profile = new ProfileResponseDTO(userId.toString(), "marcin", "Marcin", null,
            "2026-12-20", new SharingResponseDTO(true, true, true, false, false, false), List.of(), 0, 0, 0);

    @Test
    void get_returns404WithTheReason_beforeTheProfileIsMade() throws Exception {
        when(service.get(userId)).thenThrow(new ResourceNotFoundException("You have no profile yet"));

        mockMvc.perform(get("/api/profile").header("X-User-Id", userId.toString()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("You have no profile yet"));
    }

    @Test
    void save_returnsTheProfile() throws Exception {
        when(service.save(userId, new ProfileUpdateDTO("marcin", "Marcin", null))).thenReturn(profile);

        mockMvc.perform(put("/api/profile").header("X-User-Id", userId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"handle\":\"marcin\",\"displayName\":\"Marcin\",\"bio\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.handle").value("marcin"))
                .andExpect(jsonPath("$.sharing.netWorth").value(false));
    }

    @Test
    void save_returns400WithTheReason_whenTheHandleIsTaken() throws Exception {
        when(service.save(eq(userId), eq(new ProfileUpdateDTO("ola", "Marcin", null))))
                .thenThrow(new IllegalArgumentException("That handle is already taken"));

        mockMvc.perform(put("/api/profile").header("X-User-Id", userId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"handle\":\"ola\",\"displayName\":\"Marcin\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("That handle is already taken"));
    }

    @Test
    void updateSharing_passesOnlyTheSwitchesGiven() throws Exception {
        when(service.updateSharing(userId, new SharingUpdateDTO(null, null, null, null, null, true)))
                .thenReturn(profile);

        mockMvc.perform(patch("/api/profile/sharing").header("X-User-Id", userId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"netWorth\":true}"))
                .andExpect(status().isOk());
    }

    @Test
    void shareAccount_passesTheName_and404ForAnAccountThatIsntTheirs() throws Exception {
        UUID mine = UUID.randomUUID();
        UUID theirs = UUID.randomUUID();
        when(service.shareAccount(userId, mine, "Long term")).thenReturn(profile);
        when(service.shareAccount(userId, theirs, null))
                .thenThrow(new ResourceNotFoundException("That account can't be found"));

        mockMvc.perform(put("/api/profile/accounts/" + mine).header("X-User-Id", userId.toString())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"publicName\":\"Long term\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/profile/accounts/" + theirs).header("X-User-Id", userId.toString())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/profile/accounts/" + mine).header("X-User-Id", userId.toString()))
                .andExpect(status().isOk());
        verify(service).stopSharingAccount(userId, mine);
    }
}
