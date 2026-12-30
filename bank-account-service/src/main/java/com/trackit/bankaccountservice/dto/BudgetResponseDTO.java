package com.trackit.bankaccountservice.dto;

import com.trackit.bankaccountservice.budget.BudgetPeriod;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;

import java.util.List;

//The user's limits and how much of each is spent in one period. Amounts are in the main currency, and null without a rate.
public record BudgetResponseDTO(
        @Schema(implementation = BudgetPeriod.Kind.class) String period,
        @Schema(description = "The day of the month it starts on, or the weekday, where 1 is Monday") int startDay,
        String from, String to, String currency,
        List<BudgetLimitResponseDTO> limits) {

    public record BudgetLimitResponseDTO(String categoryId, @Nullable String limit, @Nullable String spent,
            @Schema(description = "What is usually still spent by the end of the period. Null without earlier periods to go by.")
            @Nullable String usuallyLeft) {
    }
}
