package com.trackit.investmentservice.controller;

import com.trackit.investmentservice.dto.AssetDaysResponseDTO;
import com.trackit.investmentservice.dto.HouseNumberResponseDTO;
import com.trackit.investmentservice.dto.HouseNumberSearchDTO;
import com.trackit.investmentservice.dto.PropertyCreateDTO;
import com.trackit.investmentservice.dto.PropertyResponseDTO;
import com.trackit.investmentservice.dto.PropertyUpdateDTO;
import com.trackit.investmentservice.dto.PropertyValueCreateDTO;
import com.trackit.investmentservice.dto.StreetResponseDTO;
import com.trackit.investmentservice.dto.TownResponseDTO;
import com.trackit.investmentservice.fx.MainCurrency;
import com.trackit.investmentservice.property.PropertyService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/properties")
@RequiredArgsConstructor
@Tag(name = "Property", description = "Flats, houses and land, added by hand")
public class PropertyController {

    private final PropertyService propertyService;

    @GetMapping
    @Operation(summary = "The user's property, in the order it was added")
    public ResponseEntity<List<PropertyResponseDTO>> getAll(
            @RequestHeader("X-User-Id") UUID userId,
            @RequestParam(required = false) String currency
    ) {
        return ResponseEntity.ok(propertyService.getAll(userId, MainCurrency.of(currency)));
    }

    @GetMapping("/days")
    @Operation(summary = "All of it together, on every day of a period")
    public ResponseEntity<AssetDaysResponseDTO> getDays(
            @RequestHeader("X-User-Id") UUID userId,
            @RequestParam LocalDate from,
            @RequestParam LocalDate to,
            @RequestParam(required = false) String currency
    ) {
        return ResponseEntity.ok(propertyService.getDays(userId, from, to, MainCurrency.of(currency)));
    }

    @GetMapping("/towns")
    @Operation(summary = "Towns whose names begin like this, the likeliest first")
    public ResponseEntity<List<TownResponseDTO>> findTowns(@RequestParam String name) {
        return ResponseEntity.ok(propertyService.findTowns(name));
    }

    @GetMapping("/towns/{townId:\\d{7}}/streets")
    @Operation(summary = "Every street of a town", description = "None in a village without street names. 502 when the government's lookup doesn't answer.")
    public ResponseEntity<List<StreetResponseDTO>> findStreets(@PathVariable String townId) {
        return ResponseEntity.ok(propertyService.findStreets(townId));
    }

    //Sent in the body, because addresses of requests end up in logs
    @PostMapping("/house-numbers")
    @Operation(summary = "Every number on a street", description = "Or in a village without street names. 502 when the government's lookup doesn't answer.")
    public ResponseEntity<List<HouseNumberResponseDTO>> findNumbers(@Valid @RequestBody HouseNumberSearchDTO request) {
        return ResponseEntity.ok(propertyService.findNumbers(request));
    }

    @PostMapping
    @Operation(summary = "Add a property", description = "A flat with an address and area needs no value: ask for its estimate next")
    public ResponseEntity<Map<String, String>> add(
            @RequestHeader("X-User-Id") UUID userId,
            @Valid @RequestBody PropertyCreateDTO request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", propertyService.add(userId, request).toString()));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Change a property", description = "Another address or area removes its estimates")
    public ResponseEntity<Void> change(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") UUID userId,
            @Valid @RequestBody PropertyUpdateDTO request
    ) {
        propertyService.change(userId, id, request);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Remove a property with its past", description = "One that was sold is better marked as sold, so that its past still counts")
    public ResponseEntity<Void> remove(@PathVariable UUID id, @RequestHeader("X-User-Id") UUID userId) {
        propertyService.remove(userId, id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/estimate")
    @Operation(summary = "Value a flat from sales nearby, and keep doing it",
            description = "Takes some seconds, at most once a day. With too few sales, only checkedOn changes. 502 when the register doesn't answer.")
    public ResponseEntity<Void> estimate(@PathVariable UUID id, @RequestHeader("X-User-Id") UUID userId) {
        propertyService.estimate(userId, id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/values")
    @Operation(summary = "Type in what the whole of it was worth on a day", description = "The newest one stops the estimates")
    public ResponseEntity<Void> addValue(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") UUID userId,
            @Valid @RequestBody PropertyValueCreateDTO request
    ) {
        propertyService.addValue(userId, id, request);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}/values/{date}")
    @Operation(summary = "Remove the value of a day")
    public ResponseEntity<Void> removeValue(
            @PathVariable UUID id,
            @PathVariable LocalDate date,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        propertyService.removeValue(userId, id, date);
        return ResponseEntity.noContent().build();
    }
}
