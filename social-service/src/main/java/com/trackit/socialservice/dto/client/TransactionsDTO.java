package com.trackit.socialservice.dto.client;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * What social-service reads of bank-account-service's /api/transactions. The bank's own description, the other side's
 * account number and the owner's note are left out on purpose. Mirrors PagedResponseDTO and TransactionResponseDTO by
 * hand.
 */
public record TransactionsDTO(List<Transaction> content, long totalElements) {

    public record Transaction(UUID id, BigDecimal amount, String currency, LocalDate bookingDate, String payee,
                              String merchantName, UUID categoryId, String categoryName, String categoryCode,
                              String direction, List<PaidBack> paidBack) {
    }

    //What others paid back of it, in one currency
    public record PaidBack(String currency, BigDecimal amount) {
    }
}
