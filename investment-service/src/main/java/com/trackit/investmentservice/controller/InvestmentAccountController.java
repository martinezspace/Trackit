package com.trackit.investmentservice.controller;

import com.trackit.investmentservice.dto.InvestmentAccountCreateDTO;
import com.trackit.investmentservice.dto.InvestmentAccountResponseDTO;
import com.trackit.investmentservice.dto.InvestmentAccountUpdateDTO;
import com.trackit.investmentservice.service.InvestmentAccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/investment-accounts")
@Tag(name = "Investment Account", description = "API for managing investment accounts")
@RequiredArgsConstructor
public class InvestmentAccountController {

    private final InvestmentAccountService investmentAccountService;

    //GET /api/investment-accounts
    @GetMapping
    @Operation(summary = "Get All Investment Accounts")
    public ResponseEntity<List<InvestmentAccountResponseDTO>> getAllAccounts(
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return ResponseEntity.ok(investmentAccountService.getAllAccountsForUser(userId));
    }

    //GET /api/investment-accounts/{id}
    @GetMapping("/{id}")
    @Operation(summary = "Get Specific Investment Account")
    public ResponseEntity<InvestmentAccountResponseDTO> getAccountById(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return ResponseEntity.ok(investmentAccountService.getAccountById(id, userId));
    }

    //POST /api/investment-accounts
    @PostMapping
    @Operation(summary = "Create a new Investment Account")
    public ResponseEntity<InvestmentAccountResponseDTO> createAccount(
            @RequestHeader("X-User-Id") UUID userId,
            @Valid @RequestBody InvestmentAccountCreateDTO request
            ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(investmentAccountService.createAccount(userId, request));
    }

    //PATCH /api/investment-accounts/{id}
    @PatchMapping("/{id}")
    @Operation(summary = "Update an existing Investment Account")
    public ResponseEntity<InvestmentAccountResponseDTO> updateAccount(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") UUID userId,
            @Valid @RequestBody InvestmentAccountUpdateDTO request
            ) {
        return ResponseEntity.ok(investmentAccountService.updateAccount(id, userId, request));
    }

    @PostMapping("/{id}/close")
    @Operation(summary = "Close an Investment Account",
            description = "It leaves the list of open accounts, and its past still counts up to the day it was closed. "
                    + "One with no shares or cash left is closed as of its last transaction.")
    public ResponseEntity<InvestmentAccountResponseDTO> closeAccount(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return ResponseEntity.ok(investmentAccountService.closeAccount(id, userId));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an Investment Account for good",
            description = "With all its transactions, imports and files. Refused while an import is running.")
    public ResponseEntity<Void> deleteAccount(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        investmentAccountService.deleteAccount(id, userId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/reopen")
    @Operation(summary = "Reopen a closed Investment Account")
    public ResponseEntity<InvestmentAccountResponseDTO> reopenAccount(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return ResponseEntity.ok(investmentAccountService.reopenAccount(id, userId));
    }
}
