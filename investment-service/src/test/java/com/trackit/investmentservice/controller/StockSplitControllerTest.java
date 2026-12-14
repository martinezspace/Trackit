package com.trackit.investmentservice.controller;

import com.trackit.investmentservice.dto.StockSplitResponseDTO;
import com.trackit.investmentservice.service.StockSplitService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(StockSplitController.class)
@TestPropertySource(properties = "internal.key=internal-service-key")
class StockSplitControllerTest {

    private static final String URL = "/api/instruments/{instrumentId}/splits";
    private static final String TEN_FOR_ONE = """
            {"splitDate": "2026-06-10", "sharesBefore": 1, "sharesAfter": 10}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private StockSplitService stockSplitService;

    private final UUID instrumentId = UUID.randomUUID();

    @Test
    void getSplits_returns200WithList() throws Exception {
        when(stockSplitService.getSplits(instrumentId)).thenReturn(List.of(response()));

        mockMvc.perform(get(URL, instrumentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sharesAfter").value("10"));
    }

    @Test
    void addSplit_returns201() throws Exception {
        when(stockSplitService.addSplit(eq(instrumentId), any())).thenReturn(response());

        mockMvc.perform(post(URL, instrumentId).header("X-Internal-Key", "internal-service-key")
                        .contentType(MediaType.APPLICATION_JSON).content(TEN_FOR_ONE))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sharesAfter").value("10"));
    }

    @Test
    void addSplit_returns403_whenKeyIsWrong() throws Exception {
        mockMvc.perform(post(URL, instrumentId).header("X-Internal-Key", "wrong")
                        .contentType(MediaType.APPLICATION_JSON).content(TEN_FOR_ONE))
                .andExpect(status().isForbidden());
        verifyNoInteractions(stockSplitService);
    }

    @Test
    void addSplit_returns400_whenSharesAreNotPositive() throws Exception {
        mockMvc.perform(post(URL, instrumentId).header("X-Internal-Key", "internal-service-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"splitDate\": \"2026-06-10\", \"sharesBefore\": 0, \"sharesAfter\": 10}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.sharesBefore").exists());
    }

    @Test
    void deleteSplit_returns204() throws Exception {
        UUID splitId = UUID.randomUUID();

        mockMvc.perform(delete(URL + "/{splitId}", instrumentId, splitId)
                        .header("X-Internal-Key", "internal-service-key"))
                .andExpect(status().isNoContent());
        verify(stockSplitService).deleteSplit(instrumentId, splitId);
    }

    @Test
    void deleteSplit_returns403_whenKeyIsWrong() throws Exception {
        mockMvc.perform(delete(URL + "/{splitId}", instrumentId, UUID.randomUUID()).header("X-Internal-Key", "wrong"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(stockSplitService);
    }

    private StockSplitResponseDTO response() {
        StockSplitResponseDTO response = new StockSplitResponseDTO();
        response.setSplitDate("2026-06-10");
        response.setSharesBefore("1");
        response.setSharesAfter("10");
        return response;
    }
}
