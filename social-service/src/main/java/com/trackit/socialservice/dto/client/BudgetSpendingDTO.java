package com.trackit.socialservice.dto.client;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

//What social-service reads of bank-account-service's /api/budget/spending. Mirrors BudgetSpendingResponseDTO by hand.
public record BudgetSpendingDTO(LocalDate from, LocalDate to, List<Spending> categories, Spending nothingSpent) {

    public record Spending(UUID categoryId, BigDecimal spent, BigDecimal usuallyLeft) {
    }
}
