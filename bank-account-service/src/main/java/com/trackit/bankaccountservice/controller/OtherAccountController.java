package com.trackit.bankaccountservice.controller;

import com.trackit.bankaccountservice.dto.OtherAccountAnswerDTO;
import com.trackit.bankaccountservice.dto.OtherAccountResponseDTO;
import com.trackit.bankaccountservice.summary.OtherAccountsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/other-accounts")
@RequiredArgsConstructor
@Tag(name = "Other accounts", description = "Accounts the user's money goes to or comes from that TrackIt doesn't have")
public class OtherAccountController {

    private final OtherAccountsService service;

    @GetMapping
    @Operation(summary = "Accounts that look like the user's own but aren't here, the largest sums first",
            description = "Without fixed-term deposits, ones not used for a year, and ones the user has answered about.")
    public List<OtherAccountResponseDTO> find(@RequestHeader("X-User-Id") UUID userId) {
        return service.find(userId);
    }

    //The number is in the body, because addresses end up in logs
    @PostMapping("/answers")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Say whether an account is the user's, and categorise its payments again")
    public void answer(@RequestHeader("X-User-Id") UUID userId, @Valid @RequestBody OtherAccountAnswerDTO request) {
        service.answer(userId, request.number(), request.answer());
    }
}
