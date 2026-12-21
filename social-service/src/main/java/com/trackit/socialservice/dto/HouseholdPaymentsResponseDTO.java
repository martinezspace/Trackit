package com.trackit.socialservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;

import java.util.List;

//Payments from the accounts shared with them, the newest first. Total is how many there are on every page.
public record HouseholdPaymentsResponseDTO(List<HouseholdPaymentResponseDTO> payments, long total) {

    //In its own currency. Mine is whether it's the user's own transaction, which they can open and mark Personal.
    public record HouseholdPaymentResponseDTO(String id,
                                              @Schema(implementation = HouseholdOwner.class) String paidBy,
                                              boolean mine, @Nullable String title, String date, String amount,
                                              String currency, @Nullable String categoryCode,
                                              @Nullable String categoryName) {
    }
}
