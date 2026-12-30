package com.trackit.socialservice.dto;

import com.trackit.socialservice.model.HouseholdBudget;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;

import java.util.List;

//The limits two partners set together, in the currency they were set in. Null amounts are unknown.
public record HouseholdBudgetResponseDTO(
        @Schema(implementation = HouseholdBudget.Period.class) String period,
        @Schema(description = "The day of the month it starts on, or the weekday, where 1 is Monday") int startDay,
        @Schema(description = "Null without limits, or when neither shares payments") @Nullable String from, @Nullable String to,
        String currency, List<HouseholdLimitResponseDTO> limits) {

    //The key, code and name are the same as in /api/household/costs
    public record HouseholdLimitResponseDTO(String key, @Nullable String code, @Nullable String name, String limit,
            @Nullable String spent,
            @Schema(description = "What is usually still spent by the end of the period. Null without earlier periods to go by.")
            @Nullable String usuallyLeft) {
    }
}
