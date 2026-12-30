package com.trackit.bankaccountservice.controller;

import com.trackit.bankaccountservice.dto.GoalRequestDTO;
import com.trackit.bankaccountservice.dto.GoalResponseDTO;
import com.trackit.bankaccountservice.goal.GoalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/goals")
@RequiredArgsConstructor
@Tag(name = "Goals", description = "What the user saves for")
public class GoalController {

    private final GoalService service;

    @GetMapping
    @Operation(summary = "Every goal, in the order they were added")
    public List<GoalResponseDTO> getGoals(
            @RequestHeader("X-User-Id") UUID userId,
            @Parameter(description = "PLN, EUR or USD, the main currency chosen in Settings. PLN without it.")
            @RequestParam(required = false) String currency) {
        return service.goals(userId, currency);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a goal", description = "There can be only one for monthly savings and one emergency fund.")
    public void addGoal(@RequestHeader("X-User-Id") UUID userId, @Valid @RequestBody GoalRequestDTO request) {
        service.add(userId, request);
    }

    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Change a goal, or what's saved for it")
    public void changeGoal(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID id,
                           @Valid @RequestBody GoalRequestDTO request) {
        service.change(userId, id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a goal")
    public void removeGoal(@RequestHeader("X-User-Id") UUID userId, @PathVariable UUID id) {
        service.remove(userId, id);
    }
}
