package com.trackit.bankaccountservice.controller;

import com.trackit.bankaccountservice.budget.BudgetPeriod;
import com.trackit.bankaccountservice.budget.BudgetService;
import com.trackit.bankaccountservice.dto.BudgetResponseDTO;
import com.trackit.bankaccountservice.dto.BudgetSpendingResponseDTO;
import com.trackit.bankaccountservice.dto.BudgetUpdateDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/budget")
@RequiredArgsConstructor
@Tag(name = "Budget", description = "Limits for spending per category, by the month or week")
public class BudgetController {

    private final BudgetService service;

    @GetMapping
    @Operation(summary = "The limits, and how much of each is spent in one period",
            description = "The period that day is in, or today's. Without any limits it's a calendar month.")
    public BudgetResponseDTO getBudget(
            @RequestHeader("X-User-Id") UUID userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate on,
            @Parameter(description = "PLN, EUR or USD, the main currency chosen in Settings. PLN without it.")
            @RequestParam(required = false) String currency) {
        return service.budget(userId, on, currency);
    }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Replace the period and every limit")
    public void saveBudget(@RequestHeader("X-User-Id") UUID userId, @Valid @RequestBody BudgetUpdateDTO request) {
        service.save(userId, request);
    }

    @GetMapping("/spending")
    @Operation(summary = "What was spent per category in a period of a budget that isn't kept here",
            description = "For a household's budget, asked by social-service.")
    public BudgetSpendingResponseDTO getSpending(
            @RequestHeader("X-User-Id") UUID userId,
            @RequestParam(required = false) List<UUID> accountIds,
            @RequestParam BudgetPeriod.Kind period,
            @RequestParam int startDay,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate on,
            @RequestParam(required = false) String currency,
            @RequestParam(defaultValue = "false") boolean withoutPersonal) {
        return service.spending(userId, accountIds, new BudgetPeriod(period, startDay), on, currency, withoutPersonal);
    }
}
