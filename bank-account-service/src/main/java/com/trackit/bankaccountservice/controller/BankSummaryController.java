package com.trackit.bankaccountservice.controller;

import com.trackit.bankaccountservice.dto.BankSummaryResponseDTO;
import com.trackit.bankaccountservice.dto.SpendingDaysResponseDTO;
import com.trackit.bankaccountservice.summary.BankSummaryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/bank-summary")
@RequiredArgsConstructor
@Tag(name = "Bank summary", description = "Income and spending of the chosen accounts, in the main currency")
public class BankSummaryController {

    private final BankSummaryService service;

    //GET /api/bank-summary?from=2025-01-01&to=2026-12-31&currency=PLN
    @Operation(summary = "Get income and spending per month and category",
            description = "Without accounts it covers all of them, closed ones too. Transfers between the user's "
                    + "own accounts are kind TRANSFER, and money moved to or from investments INVESTING.")
    @GetMapping
    public ResponseEntity<BankSummaryResponseDTO> getSummary(
            @RequestParam(required = false) List<UUID> accountIds,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "PLN, EUR or USD, the main currency chosen in Settings. PLN without it.")
            @RequestParam(required = false) String currency,
            @Parameter(description = "Leave out those marked Personal, for showing them to a partner")
            @RequestParam(defaultValue = "false") boolean withoutPersonal,
            @RequestHeader("X-User-Id") UUID userId) {
        return ResponseEntity.ok(service.summary(userId, accountIds, from, to, currency, withoutPersonal));
    }

    //GET /api/bank-summary/days?from=2026-12-01&to=2026-12-31&currency=PLN
    @Operation(summary = "Get what was spent up to each day of a period",
            description = "Counted from the period's first day. The last day is the same as the spending in the summary.")
    @GetMapping("/days")
    public SpendingDaysResponseDTO getDays(
            @RequestParam(required = false) List<UUID> accountIds,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String currency,
            @RequestParam(defaultValue = "false") boolean withoutPersonal,
            @RequestHeader("X-User-Id") UUID userId) {
        return service.days(userId, accountIds, from, to, currency, withoutPersonal);
    }
}
