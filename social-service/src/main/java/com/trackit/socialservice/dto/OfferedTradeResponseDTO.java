package com.trackit.socialservice.dto;

import jakarta.annotation.Nullable;

//A recent trade the user hasn't written about or dismissed. Only ever shown to them, so it has the quantity.
public record OfferedTradeResponseDTO(String tradeId, String date, String side, String instrumentName,
                                      @Nullable String ticker, @Nullable String quantity,
                                      @Nullable String percentBefore, @Nullable String percentAfter) {
}
