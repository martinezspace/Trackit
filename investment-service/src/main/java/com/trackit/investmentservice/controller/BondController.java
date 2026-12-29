package com.trackit.investmentservice.controller;

import com.trackit.investmentservice.bonds.BondService;
import com.trackit.investmentservice.dto.BondOfferResponseDTO;
import com.trackit.investmentservice.dto.BondPurchaseCreateDTO;
import com.trackit.investmentservice.dto.BondPurchaseResponseDTO;
import com.trackit.investmentservice.dto.BondRedemptionCreateDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/bonds")
@RequiredArgsConstructor
@Tag(name = "Treasury bonds", description = "Savings bonds such as EDO and COI, added by hand")
public class BondController {

    private final BondService bondService;

    @GetMapping("/offer")
    @Operation(summary = "The series sold in the month of a day",
            description = "Without rates for the first days of a month, until the Ministry of Finance publishes them")
    public ResponseEntity<List<BondOfferResponseDTO>> getOffer(@RequestParam LocalDate boughtOn) {
        return ResponseEntity.ok(bondService.getOffer(boughtOn));
    }

    @GetMapping
    @Operation(summary = "Bonds bought on an account, the newest first")
    public ResponseEntity<List<BondPurchaseResponseDTO>> getPurchases(
            @RequestParam UUID accountId,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return ResponseEntity.ok(bondService.getPurchases(userId, accountId));
    }

    @PostMapping
    @Operation(summary = "Add bonds that were bought",
            description = "Interest, tax and the money when they're due follow by themselves")
    public ResponseEntity<Void> buy(
            @RequestHeader("X-User-Id") UUID userId,
            @Valid @RequestBody BondPurchaseCreateDTO request
    ) {
        bondService.buy(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @PostMapping("/{id}/redemptions")
    @Operation(summary = "Give some of the bonds back early", description = "The fee and the tax are worked out")
    public ResponseEntity<Void> redeem(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") UUID userId,
            @Valid @RequestBody BondRedemptionCreateDTO request
    ) {
        bondService.redeem(userId, id, request);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Remove bonds added by mistake", description = "With their interest and everything given back early")
    public ResponseEntity<Void> remove(@PathVariable UUID id, @RequestHeader("X-User-Id") UUID userId) {
        bondService.remove(userId, id);
        return ResponseEntity.noContent().build();
    }
}
