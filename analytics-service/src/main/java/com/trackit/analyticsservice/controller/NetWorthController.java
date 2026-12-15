package com.trackit.analyticsservice.controller;

import com.trackit.analyticsservice.dto.response.NetWorthResponseDTO;
import com.trackit.analyticsservice.service.NetWorthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/analytics/net-worth")
@RequiredArgsConstructor
@Tag(name = "Net Worth", description = "What all accounts were worth together on each day")
public class NetWorthController {

    private final NetWorthService netWorthService;

    // GET /api/analytics/net-worth?from=2026-01-01&to=2026-12-31&currency=PLN&accountIds=...
    @GetMapping
    @Operation(summary = "Get net worth for every day, oldest first", description = "Everything is optional. "
            + "Without dates it covers the whole history, and without accountIds every account.")
    public ResponseEntity<NetWorthResponseDTO> getNetWorth(
            @RequestHeader("X-User-Id") UUID userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "PLN") String currency,
            @RequestParam(required = false) Set<UUID> accountIds) {
        return ResponseEntity.ok(netWorthService.getNetWorth(userId, from, to, currency, accountIds));
    }
}
