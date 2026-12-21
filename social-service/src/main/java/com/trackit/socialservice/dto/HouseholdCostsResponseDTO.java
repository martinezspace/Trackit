package com.trackit.socialservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;

import java.util.List;

/**
 * What a household spent in a period from the accounts shared with their payments, in the main currency: by who paid,
 * and by category, the biggest first. Null amounts are unknown.
 */
public record HouseholdCostsResponseDTO(String currency, List<HouseholdPayerResponseDTO> payers,
                                        List<HouseholdCategoryResponseDTO> categories) {

    //Both people are always listed. Without any account shared with its payments, sharing is false.
    public record HouseholdPayerResponseDTO(@Schema(implementation = HouseholdOwner.class) String owner,
                                            boolean sharing, @Nullable String spent) {
    }

    /**
     * The key is what /api/household/payments takes. The categories every user has carry a code, which the web app
     * names. People's own ones have only a name, and the same name is one category. Neither is for no category.
     */
    public record HouseholdCategoryResponseDTO(String key, @Nullable String code, @Nullable String name,
                                               @Nullable String amount, int count) {
    }
}
