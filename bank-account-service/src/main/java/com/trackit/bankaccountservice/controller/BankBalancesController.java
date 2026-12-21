package com.trackit.bankaccountservice.controller;

import com.trackit.bankaccountservice.dto.BankBalancesResponseDTO;
import com.trackit.bankaccountservice.summary.BankBalancesService;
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
@RequestMapping("/api/bank-balances")
@RequiredArgsConstructor
@Tag(name = "Bank balances", description = "What all the user's bank accounts held each day, for net worth")
public class BankBalancesController {

    private final BankBalancesService service;

    //GET /api/bank-balances?from=2026-01-01&to=2026-12-31&currency=PLN
    @Operation(summary = "Get the balance of bank accounts together for each day of a period",
            description = "Without accounts it covers all of them. An account counts from its first known day until it "
                    + "was closed. One whose balance the bank never gave isn't counted, and says so.")
    @GetMapping
    public ResponseEntity<BankBalancesResponseDTO> getBalances(
            @RequestParam(required = false) List<UUID> accountIds,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @Parameter(description = "PLN, EUR or USD, the main currency chosen in Settings. PLN without it.")
            @RequestParam(required = false) String currency,
            @RequestHeader("X-User-Id") UUID userId) {
        return ResponseEntity.ok(service.balances(userId, accountIds, from, to, currency));
    }
}
