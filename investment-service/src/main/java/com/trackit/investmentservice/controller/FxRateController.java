package com.trackit.investmentservice.controller;

import com.trackit.investmentservice.dto.FxRateResponseDTO;
import com.trackit.investmentservice.fx.FxRate;
import com.trackit.investmentservice.fx.FxRateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/fx-rates")
@RequiredArgsConstructor
@Tag(name = "Exchange rates", description = "NBP rates, kept here for every service")
public class FxRateController {

    private final FxRateService fxRateService;

    @Value("${internal.key}")
    private String internalServiceKey;

    //GET /api/fx-rates?since=2026-01-01
    @Operation(summary = "Get every rate needed to convert amounts since a date", description = "Internal only. "
            + "Starts a few days earlier, because the rate for a weekend or holiday is the last one before it.")
    @GetMapping
    public ResponseEntity<List<FxRateResponseDTO>> getRates(
            @RequestHeader("X-Internal-Key") String internalKey,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate since) {
        if (!internalServiceKey.equals(internalKey)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(fxRateService.getSince(since).stream().map(FxRateController::toResponseDTO).toList());
    }

    private static FxRateResponseDTO toResponseDTO(FxRate rate) {
        FxRateResponseDTO response = new FxRateResponseDTO();
        response.setCurrency(rate.currency());
        response.setDate(rate.date().toString());
        response.setPlnRate(rate.plnRate().toPlainString());
        return response;
    }
}
