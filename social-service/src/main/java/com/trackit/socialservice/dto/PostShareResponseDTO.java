package com.trackit.socialservice.dto;

import jakarta.annotation.Nullable;

//One holding in a post's portfolio, in percent before and after the trade. Without an instrument it's the cash.
public record PostShareResponseDTO(@Nullable String instrumentId, String name, @Nullable String ticker,
                                   @Nullable String percentBefore, @Nullable String percentAfter) {
}
