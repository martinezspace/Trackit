package com.trackit.investmentservice.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

//A 10-for-1 split: sharesBefore 1, sharesAfter 10
@Getter
@Setter
public class StockSplitCreateDTO {

    @NotNull(message = "Split date is required")
    private LocalDate splitDate;

    @NotNull(message = "Shares before is required")
    @Positive(message = "Shares before must be greater than 0")
    @Digits(integer = 10, fraction = 10)
    private BigDecimal sharesBefore;

    @NotNull(message = "Shares after is required")
    @Positive(message = "Shares after must be greater than 0")
    @Digits(integer = 10, fraction = 10)
    private BigDecimal sharesAfter;
}
