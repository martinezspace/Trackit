package com.trackit.bankaccountservice.controller;

import com.trackit.bankaccountservice.connection.BankConnectionService;
import com.trackit.bankaccountservice.dto.BankConnectionResponseDTO;
import com.trackit.bankaccountservice.dto.BankResponseDTO;
import com.trackit.bankaccountservice.dto.ConnectRequestDTO;
import com.trackit.bankaccountservice.dto.ConnectResponseDTO;
import com.trackit.bankaccountservice.dto.FinishConnectionDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/bank-connections")
@Tag(name = "Bank connections", description = "Reading accounts from a bank through Enable Banking")
@RequiredArgsConstructor
public class BankConnectionController {

    private final BankConnectionService connectionService;

    @GetMapping("/banks")
    @Operation(summary = "Banks that can be connected in a country")
    public ResponseEntity<List<BankResponseDTO>> banks(@RequestParam(defaultValue = "PL") String country,
                                                       @RequestHeader("X-User-Id") UUID userId) {
        return ResponseEntity.ok(connectionService.banks(userId, country));
    }

    @GetMapping
    @Operation(summary = "The user's connections, also ended ones")
    public ResponseEntity<List<BankConnectionResponseDTO>> connections(@RequestHeader("X-User-Id") UUID userId) {
        return ResponseEntity.ok(connectionService.connections(userId));
    }

    @PostMapping
    @Operation(summary = "Start connecting a bank", description = "Answers with the address where the user approves at the bank")
    public ResponseEntity<ConnectResponseDTO> connect(@Valid @RequestBody ConnectRequestDTO request,
                                                      @RequestHeader("X-User-Id") UUID userId) {
        return ResponseEntity.ok(connectionService.start(userId, request.getBankName(), request.getCountry()));
    }

    @PostMapping("/finish")
    @Operation(summary = "Finish connecting with what the bank sent back", description = "Also runs the first sync")
    public ResponseEntity<BankConnectionResponseDTO> finish(@Valid @RequestBody FinishConnectionDTO request,
                                                            @RequestHeader("X-User-Id") UUID userId) {
        return ResponseEntity.ok(connectionService.finish(userId, request.getState(), request.getCode(), request.getError()));
    }

    @PostMapping("/{id}/sync")
    @Operation(summary = "Fetch what's new now", description = "A failure is in the answer's lastError, not an error status")
    public ResponseEntity<BankConnectionResponseDTO> sync(@PathVariable UUID id, @RequestHeader("X-User-Id") UUID userId) {
        return ResponseEntity.ok(connectionService.sync(userId, id));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Disconnect", description = "Ends the consent at the bank. The accounts and their history stay.")
    public ResponseEntity<Void> disconnect(@PathVariable UUID id, @RequestHeader("X-User-Id") UUID userId) {
        connectionService.disconnect(userId, id);
        return ResponseEntity.noContent().build();
    }
}
