package com.trackit.investmentservice.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

//What the price provider answered about one instrument
@Getter
@Setter
public class PriceUpdateDTO {

    @NotNull(message = "Instrument ID is required")
    private UUID instrumentId;

    @NotBlank(message = "Provider is required")
    @Size(max = 50)
    private String provider;

    //What the provider calls it, and what its prices are in. Null when it doesn't know the instrument.
    @Size(max = 50)
    private String symbol;
    @Size(min = 3, max = 3)
    private String symbolCurrency;

    //Of the prices below. The same as symbolCurrency, except that pence are already converted to pounds.
    @Size(min = 3, max = 3)
    private String currency;

    //As they were on their day, not adjusted for later splits
    @NotNull(message = "Prices are required")
    private List<@Valid Price> prices = List.of();

    //Ones that are already known are skipped
    @NotNull(message = "Splits are required")
    private List<@Valid StockSplitCreateDTO> splits = List.of();

    @Getter
    @Setter
    public static class Price {

        @NotNull(message = "Price date is required")
        private LocalDate date;

        @NotNull(message = "Close price is required")
        @Positive(message = "Close price must be greater than 0")
        private BigDecimal close;
    }
}
