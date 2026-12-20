package com.trackit.investmentservice.dto;

import jakarta.annotation.Nullable;

//One holding's share of the whole portfolio, in percent to one decimal, never its amount
public record SplitShareResponseDTO(String instrumentId, String name, @Nullable String ticker, String percent) {
}
