package com.trackit.investmentservice.dto;

import jakarta.annotation.Nullable;

import java.util.List;

//What one share cost on every day there's a price for, the oldest first. Only the market's, never anyone's trades.
public record InstrumentPricesResponseDTO(
        String instrumentId,
        String name,
        @Nullable String ticker,
        @Nullable String currency,
        List<Day> days) {

    public record Day(String date, String price) {}
}
