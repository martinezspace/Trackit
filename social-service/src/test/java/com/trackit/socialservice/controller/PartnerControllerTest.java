package com.trackit.socialservice.controller;

import com.trackit.socialservice.dto.HouseholdResponseDTO;
import com.trackit.socialservice.dto.PersonResponseDTO;
import com.trackit.socialservice.exception.GlobalExceptionHandler;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.service.PartnerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PartnerController.class)
@Import(GlobalExceptionHandler.class)
class PartnerControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private PartnerService partners;

    private final UUID me = UUID.randomUUID();
    private final UUID ola = UUID.randomUUID();

    @Test
    void household_returnsThePartner() throws Exception {
        when(partners.household(me)).thenReturn(new HouseholdResponseDTO(new PersonResponseDTO(ola.toString(), "ola",
                "Ola", null, "2026-01-10", "NONE", false, false, "PARTNER"), "2026-12-21", null, List.of()));

        mockMvc.perform(get("/api/household").header("X-User-Id", me.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.partner.partner").value("PARTNER"))
                .andExpect(jsonPath("$.since").value("2026-12-21"))
                .andExpect(jsonPath("$.invited").isEmpty());
    }

    @Test
    void changes_return204() throws Exception {
        mockMvc.perform(post("/api/partner-invitations/" + ola).header("X-User-Id", me.toString()))
                .andExpect(status().isNoContent());
        mockMvc.perform(post("/api/partner-invitations/" + ola + "/accept").header("X-User-Id", me.toString()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/partner-invitations/" + ola).header("X-User-Id", me.toString()))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/household").header("X-User-Id", me.toString()))
                .andExpect(status().isNoContent());

        verify(partners).invite(me, ola);
        verify(partners).accept(me, ola);
        verify(partners).removeInvitation(me, ola);
        verify(partners).end(me);
    }

    @Test
    void refusals_sayWhy() throws Exception {
        doThrow(new IllegalStateException("You already have a partner. End that first")).when(partners).invite(me, ola);
        doThrow(new ResourceNotFoundException("That invitation is gone")).when(partners).accept(me, ola);

        mockMvc.perform(post("/api/partner-invitations/" + ola).header("X-User-Id", me.toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("You already have a partner. End that first"));
        mockMvc.perform(post("/api/partner-invitations/" + ola + "/accept").header("X-User-Id", me.toString()))
                .andExpect(status().isNotFound());
    }
}
