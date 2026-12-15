package com.trackit.analyticsservice.controller;

import com.trackit.analyticsservice.service.SyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/analytics/sync")
@RequiredArgsConstructor
@Tag(name = "Sync")
public class SyncController {

    private final SyncService syncService;

    // POST /api/analytics/sync
    @PostMapping
    @Operation(summary = "Copy the newest data for every chart from the other services",
            description = "502 if one of them couldn't be reached. The rest is saved, and earlier data is kept.")
    public ResponseEntity<Void> sync(@RequestHeader("X-User-Id") UUID userId) {
        syncService.sync(userId);
        return ResponseEntity.noContent().build();
    }
}
