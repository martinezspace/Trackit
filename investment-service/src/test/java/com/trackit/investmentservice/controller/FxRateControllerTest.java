package com.trackit.investmentservice.controller;

import com.trackit.investmentservice.fx.FxRate;
import com.trackit.investmentservice.fx.FxRateService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(FxRateController.class)
@TestPropertySource(properties = "internal.key=internal-service-key")
class FxRateControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FxRateService fxRateService;

    @Test
    void getRates_returnsRates() throws Exception {
        when(fxRateService.getSince(LocalDate.of(2026, 1, 5)))
                .thenReturn(List.of(new FxRate("EUR", LocalDate.of(2026, 1, 2), new BigDecimal("4.2100"))));

        mockMvc.perform(get("/api/fx-rates").param("since", "2026-01-05").header("X-Internal-Key", "internal-service-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].currency").value("EUR"))
                .andExpect(jsonPath("$[0].date").value("2026-01-02"))
                .andExpect(jsonPath("$[0].plnRate").value("4.2100"));
    }

    @Test
    void getRates_returns403_whenKeyIsWrong() throws Exception {
        mockMvc.perform(get("/api/fx-rates").param("since", "2026-01-05").header("X-Internal-Key", "wrong"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(fxRateService);
    }
}
