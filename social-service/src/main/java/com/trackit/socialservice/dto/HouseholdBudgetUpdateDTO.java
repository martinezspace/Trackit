package com.trackit.socialservice.dto;

import com.trackit.socialservice.model.HouseholdBudget;
import jakarta.annotation.Nullable;

import java.math.BigDecimal;
import java.util.List;

//The whole budget. A category that isn't listed has no limit.
public record HouseholdBudgetUpdateDTO(HouseholdBudget.Period period, int startDay, String currency, List<Limit> limits) {

    //One everyone has by its code, or one that people made by its name
    public record Limit(@Nullable String code, @Nullable String name, BigDecimal amount) {
    }
}
