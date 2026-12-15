package com.trackit.investmentservice.controller;

import com.trackit.investmentservice.dto.DailyValueResponseDTO;
import com.trackit.investmentservice.service.AccountHistoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/account-history")
@RequiredArgsConstructor
@Tag(name = "Account history", description = "What an account was worth on each day")
public class AccountHistoryController {

    private final AccountHistoryService accountHistoryService;

    //GET /api/account-history?accountId={accountId}&from=2026-01-01&to=2026-12-31
    @Operation(summary = "Get daily values", description = "One entry per day, oldest first. "
            + "Without dates it runs from the first transaction until today, or until the day the account was closed.")
    @GetMapping
    public ResponseEntity<List<DailyValueResponseDTO>> getDailyValues(
            @RequestParam UUID accountId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return ResponseEntity.ok(accountHistoryService.getDailyValues(accountId, userId, from, to));
    }
}
