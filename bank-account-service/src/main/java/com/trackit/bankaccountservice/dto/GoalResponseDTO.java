package com.trackit.bankaccountservice.dto;

import com.trackit.bankaccountservice.model.Goal;
import com.trackit.bankaccountservice.model.GoalKind;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;

//Amounts are in the main currency, and null without a rate. How far along it is, the web app works out.
public record GoalResponseDTO(
        String id,
        @Schema(implementation = GoalKind.class) String kind,
        @Nullable String name,
        @Schema(description = "What to reach, or to save each month") @Nullable String target,
        @Schema(description = "How many months of usual spending an emergency fund is for") @Nullable Integer months,
        String currency,
        @Nullable String dueOn,
        @Schema(description = "The account whose balance is what's saved") @Nullable String accountId,
        @Schema(implementation = Goal.AccountSource.class) @Nullable String accountSource,
        @Schema(description = "What the user typed in, without an account") @Nullable String saved) {
}
