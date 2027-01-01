package com.trackit.bankaccountservice.controller;

import com.trackit.bankaccountservice.category.CategoryKind;
import com.trackit.bankaccountservice.repository.TransactionFilter;
import com.trackit.bankaccountservice.model.TransactionDirection;
import io.swagger.v3.oas.annotations.Parameter;
import java.util.List;

import com.trackit.bankaccountservice.dto.PagedResponseDTO;
import com.trackit.bankaccountservice.dto.RepaymentsResponseDTO;
import com.trackit.bankaccountservice.dto.RepaymentsUpdateDTO;
import com.trackit.bankaccountservice.dto.SharedExpenseResponseDTO;
import com.trackit.bankaccountservice.dto.TransactionCreateDTO;
import com.trackit.bankaccountservice.dto.TransactionResponseDTO;
import com.trackit.bankaccountservice.dto.TransactionUpdateDTO;
import com.trackit.bankaccountservice.dto.UncategorisedGroupsResponseDTO;
import com.trackit.bankaccountservice.service.TransactionService;
import com.trackit.bankaccountservice.summary.RepaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@RequiredArgsConstructor
@RestController
@RequestMapping("/api/transactions")
@Tag(name = "Transaction", description = "API for managing bank transactions")
public class TransactionController {

    private final TransactionService service;
    private final RepaymentService repaymentService;

    //GET /api/transactions
    @GetMapping
    @Operation(summary = "Get paginated and filtered transactions for authenticated user, ordered by bookingDate descending")
    public ResponseEntity<PagedResponseDTO<TransactionResponseDTO>> getTransactions(
            @RequestHeader("X-User-Id") UUID userId,
            @Parameter(description = "No accounts means all of them")
            @RequestParam(required = false) List<UUID> accountIds,
            @RequestParam(required = false) UUID categoryId,
            @Parameter(description = "Only those without a category")
            @RequestParam(defaultValue = "false") boolean uncategorised,
            @Parameter(description = "SPENDING, INCOME, INVESTING or TRANSFER, one or more")
            @RequestParam(required = false) List<CategoryKind> kind,
            @RequestParam(required = false) TransactionDirection direction,
            @Parameter(description = "Words in the shop's or person's name or in the title, or an amount")
            @RequestParam(required = false) String search,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @Parameter(description = "Leave out those marked Personal, for showing them to a partner")
            @RequestParam(defaultValue = "false") boolean withoutPersonal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {

        // Cap page size to prevent accidentally large queries
        PageRequest pageable = PageRequest.of(page, Math.min(size, 200));
        TransactionFilter filter = new TransactionFilter(accountIds, categoryId, uncategorised, kind, direction, search,
                from, to, minAmount, maxAmount, withoutPersonal);
        return ResponseEntity.ok(service.getTransactions(userId, filter, pageable));
    }

    //GET /api/transactions/uncategorised-groups
    @GetMapping("/uncategorised-groups")
    @Operation(summary = "Uncategorised transactions in groups that remembering one choice sorts together: by the other "
            + "account's number, else by payee, and by direction. The largest group first, each with its newest few.")
    public ResponseEntity<UncategorisedGroupsResponseDTO> getUncategorisedGroups(
            @RequestHeader("X-User-Id") UUID userId,
            @Parameter(description = "No accounts means all of them")
            @RequestParam(required = false) List<UUID> accountIds) {
        return ResponseEntity.ok(service.getUncategorisedGroups(userId, accountIds));
    }

    //GET /api/transactions/shared-expenses
    @GetMapping("/shared-expenses")
    @Operation(summary = "Expenses of the last year that others seem to have paid a part of, until the user answers",
            description = "Several people sent money around the time of a larger expense. Nothing counts differently "
                    + "until the user chooses who paid, or saves an empty choice.")
    public List<SharedExpenseResponseDTO> getSharedExpenses(
            @RequestHeader("X-User-Id") UUID userId,
            @Parameter(description = "PLN, EUR or USD, the main currency chosen in Settings. PLN without it.")
            @RequestParam(required = false) String currency) {
        return repaymentService.suggestions(userId, currency);
    }

    //GET /api/transactions/{id}
    @GetMapping("/{id}")
    @Operation(summary = "Get single transaction if it belongs to the authenticated user")
    public ResponseEntity<TransactionResponseDTO> getTransaction(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") UUID userId) {
        return ResponseEntity.ok(service.getTransactionById(id, userId));
    }

    //POST /api/transactions
    @PostMapping
    @Operation(summary = "Create new transaction, idempotent on accountId and externalId combination")
    public ResponseEntity<TransactionResponseDTO> createTransaction(
            @RequestHeader("X-User-Id") UUID userId,
            @Valid @RequestBody TransactionCreateDTO request) {
        TransactionResponseDTO response = service.createTransaction(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    //PATCH /api/transactions/{id}
    @PatchMapping("/{id}")
    @Operation(summary = "Update transaction, only provided fields are applied, setting categoryId marks it as MANUAL categorization")
    public ResponseEntity<TransactionResponseDTO> updateTransaction(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") UUID userId,
            @RequestBody TransactionUpdateDTO request) {
        return ResponseEntity.ok(service.updateTransaction(id, userId, request));
    }

    //DELETE /api/transactions/{id}
    @DeleteMapping("/{id}")
    @Operation(summary = "Delete transaction, returns 400 if transaction was imported and not manually created")
    public ResponseEntity<Void> deleteTransaction(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") UUID userId) {
        service.deleteTransaction(id, userId);
        return ResponseEntity.noContent().build();
    }

    //GET /api/transactions/{id}/repayments
    @GetMapping("/{id}/repayments")
    @Operation(summary = "Who paid back a part of an expense, and who may have",
            description = "Money received from 60 days before the expense until 90 days after it, except salary, "
                    + "interest, investing and the user's own transfers.")
    public RepaymentsResponseDTO getRepayments(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") UUID userId,
            @Parameter(description = "PLN, EUR or USD, the main currency chosen in Settings. PLN without it.")
            @RequestParam(required = false) String currency) {
        return repaymentService.find(userId, id, currency);
    }

    //PUT /api/transactions/{id}/repayments
    @PutMapping("/{id}/repayments")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Say which payments pay back a part of an expense. Each lowers it, in its month and category.")
    public void saveRepayments(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") UUID userId,
            @Valid @RequestBody RepaymentsUpdateDTO request) {
        repaymentService.save(userId, id, request.transactionIds());
    }

    //POST /api/transactions/reapply-rules
    @PostMapping("/reapply-rules")
    @Operation(summary = "Re-run active rules against all uncategorized transactions, returns count of transactions categorized")
    public ResponseEntity<Integer> reapplyRules(
            @RequestHeader("X-User-Id") UUID userId) {
        return ResponseEntity.ok(service.reapplyRules(userId));
    }
}