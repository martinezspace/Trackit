package com.trackit.bankaccountservice.dto;

import jakarta.annotation.Nullable;

import java.util.List;

//What was spent since the first day of a period, for each of its days, in the main currency.
public record SpendingDaysResponseDTO(String currency, List<SpendingDayResponseDTO> days) {

    //Everything from the first day to the end of this one. Unknown from the first amount without a rate.
    public record SpendingDayResponseDTO(String date, @Nullable String spent) {
    }
}
