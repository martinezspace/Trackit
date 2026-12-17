package com.trackit.investmentservice.controller;

import com.trackit.investmentservice.dto.InstrumentPositionResponseDTO;
import com.trackit.investmentservice.dto.PortfolioResponseDTO;
import com.trackit.investmentservice.service.InstrumentPositionService;
import com.trackit.investmentservice.service.PortfolioService;
import io.swagger.v3.oas.annotations.Operation;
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
@Tag(name = "Portfolio", description = "Chosen accounts and their instruments over a period, in PLN")
public class PortfolioController {

    private final PortfolioService portfolioService;
    private final InstrumentPositionService instrumentPositionService;

    @Operation(summary = "Get value and earnings over a period",
            description = "Without accounts it covers all open ones. "
                    + "Without dates it runs from before the first transaction until today.")
    @GetMapping
    public ResponseEntity<PortfolioResponseDTO> getPortfolio(
            @RequestParam(required = false) List<UUID> accountIds,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return ResponseEntity.ok(portfolioService.getPortfolio(userId, accountIds, from, to));
    }

    @Operation(summary = "Get one instrument on the chosen accounts",
            description = "The dates only choose the prices. The position and the transactions always cover everything.")
    @GetMapping("/instruments/{instrumentId}")
    public ResponseEntity<InstrumentPositionResponseDTO> getInstrument(
            @PathVariable UUID instrumentId,
            @RequestParam(required = false) List<UUID> accountIds,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return ResponseEntity.ok(instrumentPositionService.getPosition(userId, instrumentId, accountIds, from, to));
    }
}
