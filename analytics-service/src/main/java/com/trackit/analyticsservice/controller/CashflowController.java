package com.trackit.analyticsservice.controller;

import com.trackit.analyticsservice.dto.response.CashflowResponseDTO;
import com.trackit.analyticsservice.service.CashflowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/analytics/cashflow")
@RequiredArgsConstructor
@Tag(name = "Cashflow")
public class CashflowController {

    private final CashflowService service;

    // GET /api/analytics/cashflow?from=2026-01&to=2026-12&currency=PLN&accountIds=...
    @GetMapping
    @Operation(summary = "Get income and spending per month, oldest first", description = "Transfers between your own accounts still count as both. "
            + "Everything is optional. Without months it covers the whole history, and without accountIds every account.")
    public ResponseEntity<CashflowResponseDTO> get(
            @RequestHeader("X-User-Id") UUID userId,
            @RequestParam(required = false) YearMonth from,
            @RequestParam(required = false) YearMonth to,
            @RequestParam(defaultValue = "PLN") String currency,
            @RequestParam(required = false) Set<UUID> accountIds) {
        return ResponseEntity.ok(service.getCashflow(userId, from, to, currency, accountIds));
    }
}
