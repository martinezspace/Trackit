package com.trackit.investmentservice.controller;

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
}
