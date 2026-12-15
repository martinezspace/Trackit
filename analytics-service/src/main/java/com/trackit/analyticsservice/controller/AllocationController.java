package com.trackit.analyticsservice.controller;

import com.trackit.analyticsservice.dto.response.AllocationResponseDTO;
import com.trackit.analyticsservice.service.AllocationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/analytics/allocation")
@RequiredArgsConstructor
@Tag(name = "Allocation")
public class AllocationController {

    private final AllocationService service;

    // GET /api/analytics/allocation?currency=PLN&accountIds=...
    @GetMapping
    @Operation(summary = "Get what is held now, largest first",
            description = "One item per instrument and account, and one for the cash at each broker.")
    public ResponseEntity<AllocationResponseDTO> get(
            @RequestHeader("X-User-Id") UUID userId,
            @RequestParam(defaultValue = "PLN") String currency,
            @RequestParam(required = false) Set<UUID> accountIds) {
        return ResponseEntity.ok(service.getAllocation(userId, currency, accountIds));
    }
}
