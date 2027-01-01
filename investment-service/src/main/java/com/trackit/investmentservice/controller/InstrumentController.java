package com.trackit.investmentservice.controller;

import com.trackit.investmentservice.dto.InstrumentCreateDTO;
import com.trackit.investmentservice.dto.InstrumentPricesResponseDTO;
import com.trackit.investmentservice.dto.InstrumentResponseDTO;
import com.trackit.investmentservice.service.InstrumentService;
import com.trackit.investmentservice.service.PriceHistoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.Duration;
import java.util.UUID;

@RestController
@RequestMapping("/api/instruments")
@RequiredArgsConstructor
@Tag(name = "Instruments", description = "Reference data for financial instruments")
public class InstrumentController {

    private final InstrumentService instrumentService;
    private final PriceHistoryService priceHistoryService;

    //Injected from application.yml - override with env in producation
    @Value("${internal.key}")
    private String internalServiceKey;

    //GET /api/instruments/{id}
    @Operation(summary = "Get instrument by ID", description = "Used internally when holdings or transactions need instrument details")
    @GetMapping("/{id}")
    public ResponseEntity<InstrumentResponseDTO> getById(
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(instrumentService.getById(id));
    }

    //The image itself comes straight from Elbstream, which mustn't be stored or forwarded
    @Operation(summary = "Send the browser to an instrument's logo",
            description = "For instruments the user doesn't own, such as on posts. 404 when it has none.")
    @GetMapping("/{id}/logo")
    public ResponseEntity<Void> logo(@PathVariable UUID id) {
        return instrumentService.logoOf(id)
                .map(address -> ResponseEntity.status(HttpStatus.FOUND).location(URI.create(address))
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(1))).<Void>build())
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @Operation(summary = "Every price of an instrument, in shares of today",
            description = "For instruments the user doesn't own, such as on posts. The list is empty when no price is known.")
    @GetMapping("/{id}/prices")
    public InstrumentPricesResponseDTO prices(@PathVariable UUID id) {
        return priceHistoryService.getPrices(id);
    }

    //GET /api/instruments/isin/{isin}
    @Operation(summary = "Get instrument by ISIN", description = "Primary lookup for CSV import and frontend instrument search")
    @GetMapping("/isin/{isin}")
    public ResponseEntity<InstrumentResponseDTO> getByIsin(
            @PathVariable String isin
    ) {
        return ResponseEntity.ok(instrumentService.getByIsin(isin));
    }

    //POST /api/instruments
    @Operation(summary = "Create instrument", description = "Internal only - called during CSV import")
    @PostMapping
    public ResponseEntity<InstrumentResponseDTO> createInstrument(
            @RequestHeader("X-Internal-Key") String internalKey,
            @Valid @RequestBody InstrumentCreateDTO request
            ) {
        if (!internalServiceKey.equals(internalKey)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(instrumentService.createInstrument(request));
    }
}
