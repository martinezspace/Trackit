package com.trackit.investmentservice.controller;

import com.trackit.investmentservice.service.PortfolioTransactionService;
import com.trackit.investmentservice.service.TradeSplitService;
import com.trackit.investmentservice.service.IncomeService;
import com.trackit.investmentservice.fx.MainCurrency;
import com.trackit.investmentservice.dto.PortfolioTransactionResponseDTO;
import com.trackit.investmentservice.dto.TradeResponseDTO;
import com.trackit.investmentservice.dto.IncomeResponseDTO;
import com.trackit.investmentservice.dto.InstrumentPositionResponseDTO;
import com.trackit.investmentservice.dto.PortfolioResponseDTO;
import com.trackit.investmentservice.service.InstrumentPositionService;
import com.trackit.investmentservice.service.PortfolioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import com.trackit.investmentservice.model.InstrumentType;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/portfolio")
@RequiredArgsConstructor
@Tag(name = "Portfolio", description = "Chosen accounts and their instruments over a period, in the main currency")
public class PortfolioController {

    private final PortfolioService portfolioService;
    private final InstrumentPositionService instrumentPositionService;
    private final PortfolioTransactionService portfolioTransactionService;
    private final TradeSplitService tradeSplitService;
    private final IncomeService incomeService;

    @Operation(summary = "Get value and earnings over a period",
            description = "Without accounts it covers all of them, closed ones up to the day they were closed. "
                    + "Without dates it runs from before the first transaction until today.")
    @GetMapping
    public ResponseEntity<PortfolioResponseDTO> getPortfolio(
            @RequestParam(required = false) List<UUID> accountIds,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "Only what is of this kind and held at the end, without cash")
            @RequestParam(required = false) InstrumentType kind,
            @Parameter(description = "PLN, EUR or USD, the main currency chosen in Settings. PLN without it.")
            @RequestParam(required = false) String currency,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return ResponseEntity.ok(portfolioService.getPortfolio(userId, accountIds, from, to, kind, MainCurrency.of(currency)));
    }

    @Operation(summary = "Get one instrument on the chosen accounts",
            description = "The dates choose the prices and the performance. "
                    + "The position and the transactions always cover everything.")
    @GetMapping("/instruments/{instrumentId}")
    public ResponseEntity<InstrumentPositionResponseDTO> getInstrument(
            @PathVariable UUID instrumentId,
            @RequestParam(required = false) List<UUID> accountIds,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "PLN, EUR or USD, the main currency chosen in Settings. PLN without it.")
            @RequestParam(required = false) String currency,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return ResponseEntity.ok(instrumentPositionService.getPosition(userId, instrumentId, accountIds, from, to,
                MainCurrency.of(currency)));
    }

    @Operation(summary = "Get everything that happened on the chosen accounts",
            description = "The newest first. Without accounts it covers all open ones, without dates everything.")
    @GetMapping("/transactions")
    public ResponseEntity<List<PortfolioTransactionResponseDTO>> getTransactions(
            @RequestParam(required = false) List<UUID> accountIds,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "PLN, EUR or USD, the main currency chosen in Settings. PLN without it.")
            @RequestParam(required = false) String currency,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return ResponseEntity.ok(portfolioTransactionService.getTransactions(userId, accountIds, from, to,
                MainCurrency.of(currency)));
    }

    @Operation(summary = "Get what a year brought in, and the tax on it",
            description = "Dividends by month and by who paid them, profit from sales, costs, and an estimate of Belka tax. "
                    + "Without accounts it covers all of them, without a year this one.")
    @GetMapping("/income")
    public ResponseEntity<IncomeResponseDTO> getIncome(
            @RequestParam(required = false) List<UUID> accountIds,
            @RequestParam(required = false) Integer year,
            @Parameter(description = "PLN, EUR or USD, the main currency chosen in Settings. PLN without it.")
            @RequestParam(required = false) String currency,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return ResponseEntity.ok(incomeService.getIncome(userId, accountIds, year, MainCurrency.of(currency)));
    }

    @Operation(summary = "Get recent buys and sales with what they did to the portfolio, in percent",
            description = "The newest first, since the given day. For social-service, which offers them as posts. "
                    + "Shares of the whole portfolio, every account together, at the end of the day before and of the "
                    + "trade's day.")
    @GetMapping("/trades")
    public ResponseEntity<List<TradeResponseDTO>> getTrades(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate since,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return ResponseEntity.ok(tradeSplitService.recentTrades(userId, since));
    }
}
