package com.trackit.socialservice.dto;

import jakarta.annotation.Nullable;

import java.util.List;

/**
 * What someone shares for a period, worked out as their own Profile works it out, in the viewer's main currency.
 * Anything they don't share is null, as is anything unknown, so sharing says which is which. Amounts are whole units.
 */
public record PersonNumbersResponseDTO(String currency, String from, String to, SharingResponseDTO sharing,
                                       //Saved as a share of income, from 0 to 1
                                       @Nullable String savingsRate,
                                       @Nullable String amountSaved,
                                       @Nullable String netWorth,
                                       //In percent, deposits included
                                       @Nullable String netWorthGrowth,
                                       //Every field null when not shared
                                       ReturnsResponseDTO performance,
                                       //Biggest first. Empty when they share it but own nothing.
                                       @Nullable List<HoldingShareResponseDTO> holdings) {
}
