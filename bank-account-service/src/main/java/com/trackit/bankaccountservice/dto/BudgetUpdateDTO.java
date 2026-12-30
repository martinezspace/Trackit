package com.trackit.bankaccountservice.dto;

import com.trackit.bankaccountservice.budget.BudgetPeriod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

//The whole budget. A category that isn't listed has no limit.
public record BudgetUpdateDTO(@NotNull BudgetPeriod.Kind period, @NotNull Integer startDay, @NotNull String currency,
                              @NotNull @Size(max = 200) List<@Valid @NotNull Limit> limits) {

    public record Limit(@NotNull UUID categoryId,
                        @NotNull @DecimalMin("0") @Digits(integer = 12, fraction = 2) BigDecimal amount) {
    }
}
