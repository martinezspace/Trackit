package com.trackit.bankaccountservice.dto;

import jakarta.annotation.Nullable;

import java.util.List;

//What was spent in each category in one period of a budget someone else keeps
public record BudgetSpendingResponseDTO(String from, String to, String currency, List<CategorySpendingResponseDTO> categories,
                                        CategorySpendingResponseDTO nothingSpent) {

    public record CategorySpendingResponseDTO(@Nullable String categoryId, @Nullable String spent, @Nullable String usuallyLeft) {
    }
}
