package com.trackit.investmentservice.controller;

import com.trackit.investmentservice.dto.UserInstrumentResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.service.UserInstrumentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserInstrumentController.class)
class UserInstrumentControllerTest {

    private static final String URL = "/api/user-instruments";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserInstrumentService userInstrumentService;

    private final UUID userId = UUID.randomUUID();
    private final UUID instrumentId = UUID.randomUUID();
    private final UUID intoId = UUID.randomUUID();

    @Test
    void getAll_returns200WithList() throws Exception {
        when(userInstrumentService.getAll(userId)).thenReturn(List.of(response()));

        mockMvc.perform(get(URL).header("X-User-Id", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("ETF"))
                .andExpect(jsonPath("$[0].confirmed").value(false));
    }

    @Test
    void confirm_returns200() throws Exception {
        when(userInstrumentService.confirm(eq(userId), eq(instrumentId), any())).thenReturn(response());

        mockMvc.perform(put(URL + "/" + instrumentId).header("X-User-Id", userId)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\": \"ETF\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void confirm_returns400_whenTypeIsMissingOrCountryIsNotACode() throws Exception {
        mockMvc.perform(put(URL + "/" + instrumentId).header("X-User-Id", userId)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"country\": \"Poland\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").exists())
                .andExpect(jsonPath("$.country").exists());
        verifyNoInteractions(userInstrumentService);
    }

    @Test
    void merge_returns200WithTheOneThatStays() throws Exception {
        when(userInstrumentService.merge(userId, instrumentId, intoId)).thenReturn(response());

        merge().andExpect(status().isOk()).andExpect(jsonPath("$.id").value(intoId.toString()));
    }

    @Test
    void merge_returns400_whenTheyCantBeMerged() throws Exception {
        when(userInstrumentService.merge(userId, instrumentId, intoId))
                .thenThrow(new IllegalArgumentException("These have different ISINs"));

        merge().andExpect(status().isBadRequest());
    }

    @Test
    void undoMerge_returns204() throws Exception {
        mockMvc.perform(delete(URL + "/" + instrumentId + "/merge").header("X-User-Id", userId))
                .andExpect(status().isNoContent());
    }

    @Test
    void undoMerge_returns404_whenNothingWasMerged() throws Exception {
        doThrow(new ResourceNotFoundException("no")).when(userInstrumentService).undoMerge(userId, instrumentId);

        mockMvc.perform(delete(URL + "/" + instrumentId + "/merge").header("X-User-Id", userId))
                .andExpect(status().isNotFound());
    }

    private ResultActions merge() throws Exception {
        return mockMvc.perform(post(URL + "/" + instrumentId + "/merge").header("X-User-Id", userId)
                .contentType(MediaType.APPLICATION_JSON).content("{\"intoInstrumentId\": \"" + intoId + "\"}"));
    }

    private UserInstrumentResponseDTO response() {
        UserInstrumentResponseDTO response = new UserInstrumentResponseDTO();
        response.setId(intoId.toString());
        response.setType("ETF");
        return response;
    }
}
