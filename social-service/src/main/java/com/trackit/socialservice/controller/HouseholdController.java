package com.trackit.socialservice.controller;

import com.trackit.socialservice.dto.HouseholdBudgetResponseDTO;
import com.trackit.socialservice.dto.HouseholdBudgetUpdateDTO;
import com.trackit.socialservice.dto.HouseholdCostsResponseDTO;
import com.trackit.socialservice.dto.HouseholdMoneyResponseDTO;
import com.trackit.socialservice.dto.HouseholdPaymentsResponseDTO;
import com.trackit.socialservice.dto.HouseholdSpendingDaysResponseDTO;
import com.trackit.socialservice.service.HouseholdBudgetService;
import com.trackit.socialservice.service.HouseholdService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import java.util.UUID;

@RestController
@RequestMapping("/api/household")
@RequiredArgsConstructor
@Tag(name = "Household money", description = "What two partners share with each other. 404 without a partner, 502 when "
        + "it can't be read.")
public class HouseholdController {

    private final HouseholdService service;
    private final HouseholdBudgetService budgetService;

    @GetMapping("/money")
    @Operation(summary = "The accounts both people share, what's in them and their worth every day of a period",
            description = "Without from, since the first investment.")
    public HouseholdMoneyResponseDTO money(
            @RequestHeader("X-User-Id") UUID userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String currency) {
        return service.money(userId, from, to, currency);
    }

    @GetMapping("/costs")
    @Operation(summary = "What was paid from the accounts shared with their payments, by who paid and by category",
            description = "Without payments marked Personal, transfers between one's own accounts and investing.")
    public HouseholdCostsResponseDTO costs(
            @RequestHeader("X-User-Id") UUID userId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String currency) {
        return service.costs(userId, from, to, currency);
    }

    @GetMapping("/costs/days")
    @Operation(summary = "What both people paid up to each day of a period",
            description = "Counted from its first day. Null amounts are unknown.")
    public HouseholdSpendingDaysResponseDTO costsByDay(
            @RequestHeader("X-User-Id") UUID userId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String currency) {
        return service.costsByDay(userId, from, to, currency);
    }

    @GetMapping("/payments")
    @Operation(summary = "Those payments one by one, 20 on a page, all of them or of one category",
            description = "Category is a key from /api/household/costs.")
    public HouseholdPaymentsResponseDTO payments(
            @RequestHeader("X-User-Id") UUID userId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "0") int page) {
        return service.payments(userId, from, to, category, page);
    }

    @GetMapping("/budget")
    @Operation(summary = "The limits both set together, and how much of each is spent in one period",
            description = "The period that day is in, or today's. Amounts are in the budget's own currency.")
    public HouseholdBudgetResponseDTO budget(
            @RequestHeader("X-User-Id") UUID userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate on,
            @RequestParam(required = false) String currency) {
        return budgetService.budget(userId, on, currency);
    }

    @PutMapping("/budget")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Replace the period and every limit, for both people")
    public void saveBudget(@RequestHeader("X-User-Id") UUID userId, @RequestBody HouseholdBudgetUpdateDTO request) {
        budgetService.save(userId, request);
    }
}
