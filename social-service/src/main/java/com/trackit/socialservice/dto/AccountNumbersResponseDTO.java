package com.trackit.socialservice.dto;

import jakarta.annotation.Nullable;

import java.util.List;

/**
 * One shared investment account, named by its public name, or by its kind (accountType, as investment-service names
 * them) and broker without one. Never the owner's own name for it.
 */
public record AccountNumbersResponseDTO(String accountType, String broker, @Nullable String accountName,
                                        //Every field null when returns aren't shared
                                        ReturnsResponseDTO performance,
                                        //Biggest first, cash included. Empty when it holds nothing, null when unknown.
                                        @Nullable List<HoldingShareResponseDTO> holdings) {
}
