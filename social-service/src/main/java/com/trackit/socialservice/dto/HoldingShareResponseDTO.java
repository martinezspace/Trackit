package com.trackit.socialservice.dto;

import jakarta.annotation.Nullable;

//One holding as a share of everything, from 0 to 1, rounded to a tenth of a percent. Never its amount. The cash has no
//instrument.
public record HoldingShareResponseDTO(@Nullable String instrumentId, String name, @Nullable String ticker, String share) {
}
