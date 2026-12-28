package com.trackit.bankaccountservice.controller;

import com.trackit.bankaccountservice.dto.RecurringAnswerDTO;
import com.trackit.bankaccountservice.dto.RecurringPaymentsResponseDTO;
import com.trackit.bankaccountservice.summary.RecurringService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/recurring-payments")
@RequiredArgsConstructor
@Tag(name = "Recurring payments", description = "Subscriptions and bills, found in the user's transactions")
public class RecurringPaymentController {

    private final RecurringService service;

    @GetMapping
    @Operation(summary = "Payments that come back every week, month, quarter or year",
            description = "The ones still paid first, the most expensive a year on top. Ones that ended within the last "
                    + "year follow.")
    public RecurringPaymentsResponseDTO find(
            @RequestHeader("X-User-Id") UUID userId,
            @Parameter(description = "PLN, EUR or USD, the main currency chosen in Settings. PLN without it.")
            @RequestParam(required = false) String currency) {
        return service.find(userId, currency);
    }

    //The payee is in the body, because addresses end up in logs
    @PostMapping("/answers")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Say that payments to someone aren't recurring, or that they are after all")
    public void answer(@RequestHeader("X-User-Id") UUID userId, @Valid @RequestBody RecurringAnswerDTO request) {
        service.answer(userId, request.payee(), request.currency(), request.recurring());
    }
}
