package com.trackit.socialservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;

import java.util.List;

/**
 * The accounts two partners share with each other, the user's own shared ones too, so that both see the same. In the
 * main currency, for a period. Null amounts are unknown. From and to are null when nothing is shared.
 */
public record HouseholdMoneyResponseDTO(String currency, @Nullable String from, @Nullable String to,
                                        List<HouseholdPartResponseDTO> parts) {

    //One person's, or the accounts they hold together
    public record HouseholdPartResponseDTO(@Schema(implementation = HouseholdOwner.class) String owner,
                                           List<HouseholdDayResponseDTO> days,
                                           List<HouseholdAccountResponseDTO> accounts) {
    }

    //Investments and bank balances together are what there was. 0 before the first of them.
    public record HouseholdDayResponseDTO(String date, @Nullable String investments,
                                          @Nullable String withoutEarnings, @Nullable String banks) {
    }

    /**
     * Under the owner's name for it. A bank account has no broker, returns or holdings, and accountType only when the
     * bank gave it. A bank balance the bank never gave isn't counted, and is null.
     */
    public record HouseholdAccountResponseDTO(String accountId, boolean bank, String name, @Nullable String broker,
                                              @Nullable String accountType, @Nullable String value,
                                              @Nullable String earned, ReturnsResponseDTO returns,
                                              @Nullable String cash, List<HouseholdHoldingResponseDTO> holdings) {
    }

    public record HouseholdHoldingResponseDTO(String instrumentId, String name, @Nullable String ticker,
                                              @Nullable String value, @Nullable String earned,
                                              ReturnsResponseDTO returns) {
    }
}
