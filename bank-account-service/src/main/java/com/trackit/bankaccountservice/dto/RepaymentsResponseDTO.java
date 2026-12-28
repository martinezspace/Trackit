package com.trackit.bankaccountservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;

import java.util.List;

//Who paid back a part of an expense, and who may have. Amounts in the main currency are null without a rate.
public record RepaymentsResponseDTO(
        String currency,
        @Schema(description = "The whole expense, in the main currency") @Nullable String cost,
        @Schema(description = "The chosen ones first, then those TrackIt suggests, then the largest") List<RepaymentResponseDTO> payments) {

    public record RepaymentResponseDTO(String id, @Nullable String payee, @Nullable String description,
                                       String bookingDate, String amount, String currency,
                                       @Schema(description = "In the main currency, at the rate of its day")
                                       @Nullable String worth,
                                       boolean chosen,
                                       @Schema(description = "Likely for this expense, until the user has answered")
                                       boolean suggested) {
    }
}
