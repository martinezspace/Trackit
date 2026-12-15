package com.trackit.analyticsservice.controller;

import com.trackit.analyticsservice.dto.response.MonthlyInvestmentsResponseDTO;
import com.trackit.analyticsservice.service.InvestmentFlowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/analytics/monthly-investments")
@RequiredArgsConstructor
@Tag(name = "Monthly Investments")
public class MonthlyInvestmentController {

    private final InvestmentFlowService service;

    // GET /api/analytics/monthly-investments?from=2026-01&to=2026-12&currency=PLN&accountIds=...
    @GetMapping
    @Operation(summary = "Get deposits, income, costs and realized profit per month, oldest first", description = "Fees of trades are already part of the realized profit. "
            + "Everything is optional. Without months it covers the whole history, and without accountIds every account.")
    public ResponseEntity<MonthlyInvestmentsResponseDTO> get(
            @RequestHeader("X-User-Id") UUID userId,
            @RequestParam(required = false) YearMonth from,
            @RequestParam(required = false) YearMonth to,
            @RequestParam(defaultValue = "PLN") String currency,
            @RequestParam(required = false) Set<UUID> accountIds) {
        return ResponseEntity.ok(service.getMonths(userId, from, to, currency, accountIds));
    }
}
