package com.trackit.investmentservice.controller;

import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.dto.PortfolioTransactionResponseDTO;
import com.trackit.investmentservice.service.PortfolioTransactionService;
import com.trackit.investmentservice.service.TradeSplitService;
import com.trackit.investmentservice.dto.TradeResponseDTO;
import com.trackit.investmentservice.dto.IncomeResponseDTO;
import com.trackit.investmentservice.dto.InstrumentPositionResponseDTO;
import com.trackit.investmentservice.dto.PortfolioResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.service.InstrumentPositionService;
import com.trackit.investmentservice.service.IncomeService;
import com.trackit.investmentservice.service.PortfolioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PortfolioController.class)
class PortfolioControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TradeSplitService tradeSplitService;
    @MockitoBean
    private PortfolioService portfolioService;
    @MockitoBean
    private InstrumentPositionService instrumentPositionService;
    @MockitoBean
    private PortfolioTransactionService portfolioTransactionService;
    @MockitoBean
    private IncomeService incomeService;

    private final UUID userId = UUID.randomUUID();
    private final PortfolioResponseDTO portfolio = new PortfolioResponseDTO();

    @Test
    void getPortfolio_coversEverything_whenNothingIsChosen() throws Exception {
        portfolio.setTo("2026-01-10");
        when(portfolioService.getPortfolio(userId, null, null, null, null, "PLN")).thenReturn(portfolio);

        mockMvc.perform(get("/api/portfolio").header("X-User-Id", userId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.to").value("2026-01-10"));
    }

    @Test
    void getPortfolio_passesAccountsDatesAndKindOn() throws Exception {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        portfolio.setCurrency("PLN");
        when(portfolioService.getPortfolio(userId, List.of(first, second),
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31), InstrumentType.ETF, "EUR")).thenReturn(portfolio);

        mockMvc.perform(get("/api/portfolio").header("X-User-Id", userId)
                        .param("accountIds", first.toString(), second.toString())
                        .param("from", "2026-01-01").param("to", "2026-01-31").param("kind", "ETF")
                        .param("currency", "EUR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currency").value("PLN"));
    }

    @Test
    void getPortfolio_isRefused_whenTheCurrencyIsNotOneOfTheChoices() throws Exception {
        mockMvc.perform(get("/api/portfolio").header("X-User-Id", userId).param("currency", "GBP"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Amounts can be shown in PLN, EUR or USD"));
    }

    @Test
    void getInstrument_passesTheInstrumentAccountsAndDatesOn() throws Exception {
        UUID instrumentId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        InstrumentPositionResponseDTO position = new InstrumentPositionResponseDTO();
        position.setName("Share");
        when(instrumentPositionService.getPosition(userId, instrumentId, List.of(accountId),
                LocalDate.of(2026, 1, 1), null, "PLN")).thenReturn(position);

        mockMvc.perform(get("/api/portfolio/instruments/{id}", instrumentId).header("X-User-Id", userId)
                        .param("accountIds", accountId.toString()).param("from", "2026-01-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Share"));
    }

    @Test
    void getInstrument_isNotFound_whenTheUserNeverTradedIt() throws Exception {
        UUID instrumentId = UUID.randomUUID();
        when(instrumentPositionService.getPosition(userId, instrumentId, null, null, null, "PLN"))
                .thenThrow(new ResourceNotFoundException("Instrument Not Found: " + instrumentId));

        mockMvc.perform(get("/api/portfolio/instruments/{id}", instrumentId).header("X-User-Id", userId))
                .andExpect(status().isNotFound());
    }

    @Test
    void getTransactions_passesAccountsAndDatesOn() throws Exception {
        UUID accountId = UUID.randomUUID();
        PortfolioTransactionResponseDTO transaction = new PortfolioTransactionResponseDTO();
        transaction.setInstrumentName("Share");
        when(portfolioTransactionService.getTransactions(userId, List.of(accountId), LocalDate.of(2026, 1, 1), null, "PLN"))
                .thenReturn(List.of(transaction));

        mockMvc.perform(get("/api/portfolio/transactions").header("X-User-Id", userId)
                        .param("accountIds", accountId.toString()).param("from", "2026-01-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].instrumentName").value("Share"));
    }

    @Test
    void getIncome_passesAccountsYearAndCurrencyOn() throws Exception {
        UUID accountId = UUID.randomUUID();
        IncomeResponseDTO income = new IncomeResponseDTO();
        income.setYear(2025);
        when(incomeService.getIncome(userId, List.of(accountId), 2025, "EUR")).thenReturn(income);

        mockMvc.perform(get("/api/portfolio/income").header("X-User-Id", userId)
                        .param("accountIds", accountId.toString()).param("year", "2025").param("currency", "EUR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.year").value(2025));
    }

    @Test
    void getTrades_givesSharesSinceTheDay() throws Exception {
        when(tradeSplitService.recentTrades(userId, LocalDate.of(2026, 12, 6))).thenReturn(List.of(new TradeResponseDTO(
                "t1", "2026-12-19", "BUY", "a1", "i1", "Novo Nordisk", "NVO", "10", "0.0", "3.0", List.of(), List.of(),
                "5.0", "4.9")));

        mockMvc.perform(get("/api/portfolio/trades").header("X-User-Id", userId).param("since", "2026-12-06"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].percentAfter").value("3.0"));
    }
}
