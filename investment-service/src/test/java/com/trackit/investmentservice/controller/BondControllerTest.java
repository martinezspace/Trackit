package com.trackit.investmentservice.controller;

import com.trackit.investmentservice.bonds.BondService;
import com.trackit.investmentservice.dto.BondOfferResponseDTO;
import com.trackit.investmentservice.dto.BondPurchaseResponseDTO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BondController.class)
class BondControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BondService bondService;

    private final UUID userId = UUID.randomUUID();
    private final UUID id = UUID.randomUUID();

    @Test
    void getOffer_returnsTheSeriesOfTheMonth() throws Exception {
        BondOfferResponseDTO edo = new BondOfferResponseDTO();
        edo.setSeries("EDO1236");
        when(bondService.getOffer(LocalDate.of(2026, 12, 20))).thenReturn(List.of(edo));

        mockMvc.perform(get("/api/bonds/offer").param("boughtOn", "2026-12-20").header("X-User-Id", userId))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].series").value("EDO1236"));
    }

    @Test
    void getPurchases_returnsThoseOfTheAccount() throws Exception {
        BondPurchaseResponseDTO purchase = new BondPurchaseResponseDTO();
        purchase.setHeld(10);
        when(bondService.getPurchases(userId, id)).thenReturn(List.of(purchase));

        mockMvc.perform(get("/api/bonds").param("accountId", id.toString()).header("X-User-Id", userId))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].held").value(10));
    }

    @Test
    void buy_returns201() throws Exception {
        buy("EDO1236", 10).andExpect(status().isCreated());
        verify(bondService).buy(eq(userId), any());
    }

    @Test
    void buy_returns400_whenTheSeriesOrTheNumberIsWrong() throws Exception {
        buy("edo", 10).andExpect(status().isBadRequest());
        buy("EDO1236", 0).andExpect(status().isBadRequest());
        verifyNoInteractions(bondService);
    }

    @Test
    void redeem_returns400WithTheReason_whenThereAreNotEnough() throws Exception {
        doThrow(new IllegalArgumentException("There aren't that many of these bonds left"))
                .when(bondService).redeem(eq(userId), eq(id), any());

        mockMvc.perform(post("/api/bonds/{id}/redemptions", id).header("X-User-Id", userId)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"date\": \"2026-12-18\", \"quantity\": 4}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("There aren't that many of these bonds left"));
    }

    @Test
    void remove_returns204() throws Exception {
        mockMvc.perform(delete("/api/bonds/{id}", id).header("X-User-Id", userId)).andExpect(status().isNoContent());
        verify(bondService).remove(userId, id);
    }

    private org.springframework.test.web.servlet.ResultActions buy(String series, int quantity) throws Exception {
        return mockMvc.perform(post("/api/bonds").header("X-User-Id", userId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"accountId\": \"%s\", \"series\": \"%s\", \"boughtOn\": \"2026-12-20\", \"quantity\": %d}"
                        .formatted(id, series, quantity)));
    }
}
