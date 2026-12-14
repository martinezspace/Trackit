package com.trackit.investmentservice.controller;

import com.trackit.investmentservice.dto.StockSplitCreateDTO;
import com.trackit.investmentservice.dto.StockSplitResponseDTO;
import com.trackit.investmentservice.service.StockSplitService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/instruments/{instrumentId}/splits")
@RequiredArgsConstructor
@Tag(name = "Share splits", description = "Splits of an instrument, applied to every account that holds it")
public class StockSplitController {

    private final StockSplitService stockSplitService;

    @Value("${internal.key}")
    private String internalServiceKey;

    //GET /api/instruments/{instrumentId}/splits
    @Operation(summary = "Get splits", description = "Oldest first")
    @GetMapping
    public ResponseEntity<List<StockSplitResponseDTO>> getSplits(@PathVariable UUID instrumentId) {
        return ResponseEntity.ok(stockSplitService.getSplits(instrumentId));
    }

    //POST /api/instruments/{instrumentId}/splits
    @Operation(summary = "Add a split", description = "Internal only, because it changes the holdings of every user. "
            + "A 10-for-1 split has sharesBefore 1 and sharesAfter 10.")
    @PostMapping
    public ResponseEntity<StockSplitResponseDTO> addSplit(
            @RequestHeader("X-Internal-Key") String internalKey,
            @PathVariable UUID instrumentId,
            @Valid @RequestBody StockSplitCreateDTO request) {
        if (!internalServiceKey.equals(internalKey)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(stockSplitService.addSplit(instrumentId, request));
    }

    //DELETE /api/instruments/{instrumentId}/splits/{splitId}
    @Operation(summary = "Delete a split", description = "Internal only - takes back a split that was entered wrongly")
    @DeleteMapping("/{splitId}")
    public ResponseEntity<Void> deleteSplit(
            @RequestHeader("X-Internal-Key") String internalKey,
            @PathVariable UUID instrumentId,
            @PathVariable UUID splitId) {
        if (!internalServiceKey.equals(internalKey)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        stockSplitService.deleteSplit(instrumentId, splitId);
        return ResponseEntity.noContent().build();
    }
}
