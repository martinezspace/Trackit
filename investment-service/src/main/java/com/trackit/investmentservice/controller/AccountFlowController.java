package com.trackit.investmentservice.controller;

import com.trackit.investmentservice.dto.AccountFlowResponseDTO;
import com.trackit.investmentservice.service.AccountFlowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/account-flows")
@RequiredArgsConstructor
@Tag(name = "Account flows", description = "Deposits, withdrawals, income, costs and realized profit")
public class AccountFlowController {

    private final AccountFlowService accountFlowService;

    //GET /api/account-flows?accountId={accountId}
    @Operation(summary = "Get flows per day", description = "Oldest first, only days on which something happened")
    @GetMapping
    public ResponseEntity<List<AccountFlowResponseDTO>> getFlows(
            @RequestParam UUID accountId,
            @RequestHeader("X-User-Id") UUID userId
    ) {
        return ResponseEntity.ok(accountFlowService.getFlows(accountId, userId));
    }
}
