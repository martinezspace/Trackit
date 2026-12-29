package com.trackit.investmentservice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
public class BondPurchaseCreateDTO {

    @NotNull(message = "Account is required")
    private UUID accountId;

    @NotNull(message = "Series is required")
    @Pattern(regexp = "^[A-Z]{3}\\d{4}$", message = "Series must be like EDO1236")
    private String series;

    @NotNull(message = "Date is required")
    private LocalDate boughtOn;

    @NotNull(message = "Number of bonds is required")
    @Positive(message = "Number of bonds must be above 0")
    @Max(value = 1_000_000, message = "Number of bonds is too high")
    private Integer quantity;

    //Paid with bonds that were due, which costs a little less than 100 zł for one
    private boolean exchanged;
}
