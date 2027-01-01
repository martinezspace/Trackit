package com.trackit.socialservice.dto;

import jakarta.annotation.Nullable;

import java.util.List;

/** What a household spent since the first day of a period, for each of its days, in the main currency. */
public record HouseholdSpendingDaysResponseDTO(String currency, List<HouseholdSpendingDayResponseDTO> days) {

    public record HouseholdSpendingDayResponseDTO(String date, @Nullable String spent) {
    }
}
