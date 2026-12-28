package com.trackit.bankaccountservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;

//An expense others seem to have paid a part of, for the user to confirm
public record SharedExpenseResponseDTO(
        String id, @Nullable String title, String bookingDate,
        @Schema(description = "How many people sent money") int people,
        String currency,
        @Schema(description = "What they sent together, in the main currency. Null without a rate.") @Nullable String amount) {
}
