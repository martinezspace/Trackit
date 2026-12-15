package com.trackit.analyticsservice.controller;

import com.trackit.analyticsservice.dto.response.CategorySpendingResponseDTO;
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
@RequestMapping("/api/analytics/category-spending")
@RequiredArgsConstructor
@Tag(name = "Category Spending")
public class CategorySpendingController {

    private final CashflowService service;

    // GET /api/analytics/category-spending?from=2026-01&to=2026-12&currency=PLN&accountIds=...
    @GetMapping
    @Operation(summary = "Get spending per month and category, oldest first", description = "Spending without a category is included. "
            + "Everything is optional. Without months it covers the whole history, and without accountIds every account.")
    public ResponseEntity<CategorySpendingResponseDTO> get(
            @RequestHeader("X-User-Id") UUID userId,
            @RequestParam(required = false) YearMonth from,
            @RequestParam(required = false) YearMonth to,
            @RequestParam(defaultValue = "PLN") String currency,
            @RequestParam(required = false) Set<UUID> accountIds) {
        return ResponseEntity.ok(service.getCategorySpending(userId, from, to, currency, accountIds));
    }
}
