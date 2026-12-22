package com.trackit.bankaccountservice.controller;

import com.trackit.bankaccountservice.dto.PagedResponseDTO;
import com.trackit.bankaccountservice.dto.SyncLogResponseDTO;
import com.trackit.bankaccountservice.service.SyncLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

//Only for reading. BankSyncService writes the log, because completing a sync moves the day the next one starts from.
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/bank-connections/{connectionId}/syncs")
@Tag(name = "Sync Log", description = "What each bank sync fetched")
public class SyncLogController {

    private final SyncLogService service;

    //GET /api/bank-connections/{connectionId}/syncs
    @GetMapping
    @Operation(summary = "Get paginated sync history for a connection, ordered newest first")
    public ResponseEntity<PagedResponseDTO<SyncLogResponseDTO>> getSyncLogs(
            @PathVariable UUID connectionId,
            @RequestHeader("X-User-Id") UUID userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(
                service.getSyncLogsForConnection(connectionId, userId, PageRequest.of(page, size)));
    }
}
