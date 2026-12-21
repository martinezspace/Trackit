package com.trackit.socialservice.dto;

import jakarta.annotation.Nullable;

/**
 * A recent trade in a shared account that the user hasn't written about or dismissed, with the account as followers
 * would see it named. Only ever shown to the user, so it has the quantity.
 */
public record OfferedTradeResponseDTO(String tradeId, String date, String side, String instrumentId,
                                      String instrumentName,
                                      String accountType, String broker, @Nullable String accountName,
                                      @Nullable String ticker, @Nullable String quantity,
                                      @Nullable String percentBefore, @Nullable String percentAfter) {
}
