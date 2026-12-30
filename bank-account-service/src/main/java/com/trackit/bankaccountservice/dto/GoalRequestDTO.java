package com.trackit.bankaccountservice.dto;

import com.trackit.bankaccountservice.model.Goal;
import com.trackit.bankaccountservice.model.GoalKind;
import jakarta.annotation.Nullable;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

//The whole goal, also when changing one. Its kind stays.
public record GoalRequestDTO(
        @NotNull GoalKind kind,
        @Nullable @Size(max = 100) String name,
        @Nullable @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal target,
        @Nullable @Min(1) @Max(60) Integer months,
        @NotNull String currency,
        @Nullable LocalDate dueOn,
        @Nullable UUID accountId,
        @Nullable Goal.AccountSource accountSource,
        @Nullable @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal saved) {
}
