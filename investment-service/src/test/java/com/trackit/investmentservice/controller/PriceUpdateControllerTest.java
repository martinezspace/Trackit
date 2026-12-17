package com.trackit.investmentservice.controller;

import java.util.UUID;
import com.trackit.investmentservice.dto.LogoRequestDTO;
import com.trackit.investmentservice.prices.InstrumentLogoService;
import com.trackit.investmentservice.dto.PriceRequestDTO;
import com.trackit.investmentservice.dto.PriceUpdateDTO;
import com.trackit.investmentservice.prices.PriceUpdateService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PriceUpdateController.class)
@TestPropertySource(properties = "internal.key=internal-service-key")
class PriceUpdateControllerTest {

    //Exactly what price-worker sends
    private static final String UPDATE = """
            {"instrumentId": "6a1f7a3e-0f0f-4d55-9a30-0b7d8d3f1c11", "provider": "EODHD", "symbol": "SHR.US",
             "symbolCurrency": "USD", "currency": "USD",
             "prices": [{"date": "2026-01-05", "close": 12.5}],
             "splits": [{"splitDate": "2026-01-05", "sharesBefore": 1, "sharesAfter": 10}]}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PriceUpdateService priceUpdateService;
    @MockitoBean
    private InstrumentLogoService logoService;

    @Test
    void getDue_returnsWhatNeedsPrices() throws Exception {
        PriceRequestDTO request = new PriceRequestDTO();
        request.setTicker("SHR.US");
        request.setFrom("2026-01-05");
        when(priceUpdateService.getDue("EODHD")).thenReturn(List.of(request));

        mockMvc.perform(get("/api/price-updates").param("provider", "EODHD")
                        .header("X-Internal-Key", "internal-service-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ticker").value("SHR.US"))
                .andExpect(jsonPath("$[0].from").value("2026-01-05"));
    }

    @Test
    void save_passesPricesAndSplitsOn() throws Exception {
        mockMvc.perform(post("/api/price-updates").header("X-Internal-Key", "internal-service-key")
                        .contentType(MediaType.APPLICATION_JSON).content(UPDATE))
                .andExpect(status().isNoContent());

        ArgumentCaptor<PriceUpdateDTO> update = ArgumentCaptor.forClass(PriceUpdateDTO.class);
        verify(priceUpdateService).save(update.capture());
        assertThat(update.getValue().getPrices().getFirst().getClose()).isEqualByComparingTo("12.5");
        assertThat(update.getValue().getSplits().getFirst().getSplitDate()).isEqualTo(LocalDate.of(2026, 1, 5));
    }

    @Test
    void save_returns400_whenAPriceIsZero() throws Exception {
        mockMvc.perform(post("/api/price-updates").header("X-Internal-Key", "internal-service-key")
                        .contentType(MediaType.APPLICATION_JSON).content(UPDATE.replace("12.5", "0")))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(priceUpdateService);
    }

    @Test
    void bothReturn403_whenTheKeyIsWrong() throws Exception {
        mockMvc.perform(get("/api/price-updates").param("provider", "EODHD").header("X-Internal-Key", "wrong"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/price-updates").header("X-Internal-Key", "wrong")
                        .contentType(MediaType.APPLICATION_JSON).content(UPDATE))
                .andExpect(status().isForbidden());
        verifyNoInteractions(priceUpdateService);
    }

    @Test
    void logos_areListedAndSaved() throws Exception {
        UUID id = UUID.randomUUID();
        when(logoService.getDue("EODHD")).thenReturn(List.of(new LogoRequestDTO(id.toString(), "SHR.US")));

        mockMvc.perform(get("/api/price-updates/logos").param("provider", "EODHD")
                        .header("X-Internal-Key", "internal-service-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].symbol").value("SHR.US"));
        mockMvc.perform(put("/api/price-updates/logos/{id}", id).header("X-Internal-Key", "internal-service-key")
                        .contentType(MediaType.IMAGE_PNG).content(new byte[]{1, 2}))
                .andExpect(status().isNoContent());
        //Nothing means there is none
        mockMvc.perform(put("/api/price-updates/logos/{id}", id).header("X-Internal-Key", "internal-service-key")
                        .contentType(MediaType.IMAGE_PNG))
                .andExpect(status().isNoContent());

        verify(logoService).save(id, new byte[]{1, 2});
        verify(logoService).save(id, null);
    }

    @Test
    void logos_return403_whenTheKeyIsWrong() throws Exception {
        mockMvc.perform(get("/api/price-updates/logos").param("provider", "EODHD").header("X-Internal-Key", "wrong"))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/price-updates/logos/{id}", UUID.randomUUID()).header("X-Internal-Key", "wrong")
                        .contentType(MediaType.IMAGE_PNG).content(new byte[]{1, 2}))
                .andExpect(status().isForbidden());
        verifyNoInteractions(logoService);
    }
}
