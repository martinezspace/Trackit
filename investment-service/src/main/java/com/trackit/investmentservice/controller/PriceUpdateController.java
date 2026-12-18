package com.trackit.investmentservice.controller;

import com.trackit.investmentservice.dto.PriceRequestDTO;
import com.trackit.investmentservice.dto.PriceUpdateDTO;
import com.trackit.investmentservice.prices.PriceUpdateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/price-updates")
@RequiredArgsConstructor
@Tag(name = "Price updates", description = "Internal only, for price-worker")
public class PriceUpdateController {

    private final PriceUpdateService priceUpdateService;

    @Value("${internal.key}")
    private String internalServiceKey;

    //GET /api/price-updates?provider=EODHD
    @Operation(summary = "Get the instruments that need prices", description = "The most important first. "
            + "Held ones are due every day, the others every week.")
    @GetMapping
    public ResponseEntity<List<PriceRequestDTO>> getDue(
            @RequestHeader("X-Internal-Key") String internalKey,
            @RequestParam String provider) {
        if (!internalServiceKey.equals(internalKey)) return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        return ResponseEntity.ok(priceUpdateService.getDue(provider));
    }

    //POST /api/price-updates
    @Operation(summary = "Save what the provider answered about one instrument")
    @PostMapping
    public ResponseEntity<Void> save(
            @RequestHeader("X-Internal-Key") String internalKey,
            @Valid @RequestBody PriceUpdateDTO update) {
        if (!internalServiceKey.equals(internalKey)) return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        priceUpdateService.save(update);
        return ResponseEntity.noContent().build();
    }
}
