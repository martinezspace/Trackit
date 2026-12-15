package com.trackit.investmentservice.controller;

import com.trackit.investmentservice.dto.InstrumentConfirmDTO;
import com.trackit.investmentservice.dto.InstrumentMergeDTO;
import com.trackit.investmentservice.dto.UserInstrumentResponseDTO;
import com.trackit.investmentservice.service.UserInstrumentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/user-instruments")
@RequiredArgsConstructor
@Tag(name = "User instruments", description = "What the user says their instruments are. Never affects other users.")
public class UserInstrumentController {

    private final UserInstrumentService userInstrumentService;

    //GET /api/user-instruments
    @Operation(summary = "Get every instrument the user traded", description = "Type and country are a guess until confirmed")
    @GetMapping
    public ResponseEntity<List<UserInstrumentResponseDTO>> getAll(@RequestHeader("X-User-Id") UUID userId) {
        return ResponseEntity.ok(userInstrumentService.getAll(userId));
    }

    //PUT /api/user-instruments/{instrumentId}
    @Operation(summary = "Confirm or correct the type and country")
    @PutMapping("/{instrumentId}")
    public ResponseEntity<UserInstrumentResponseDTO> confirm(
            @PathVariable UUID instrumentId,
            @Valid @RequestBody InstrumentConfirmDTO request,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return ResponseEntity.ok(userInstrumentService.confirm(userId, instrumentId, request));
    }

    //POST /api/user-instruments/{instrumentId}/merge
    @Operation(summary = "Merge into another instrument", description = "For the same share at two brokers. "
            + "Returns the one that stays. Later imports follow the merge too.")
    @PostMapping("/{instrumentId}/merge")
    public ResponseEntity<UserInstrumentResponseDTO> merge(
            @PathVariable UUID instrumentId,
            @Valid @RequestBody InstrumentMergeDTO request,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return ResponseEntity.ok(userInstrumentService.merge(userId, instrumentId, request.getIntoInstrumentId()));
    }

    //DELETE /api/user-instruments/{instrumentId}/merge
    @Operation(summary = "Undo a merge")
    @DeleteMapping("/{instrumentId}/merge")
    public ResponseEntity<Void> undoMerge(
            @PathVariable UUID instrumentId,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        userInstrumentService.undoMerge(userId, instrumentId);
        return ResponseEntity.noContent().build();
    }
}
