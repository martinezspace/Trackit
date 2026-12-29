package com.trackit.investmentservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class BondRedemptionCreateDTO {

    @NotNull(message = "Date is required")
    private LocalDate date;

    @NotNull(message = "Number of bonds is required")
    @Positive(message = "Number of bonds must be above 0")
    private Integer quantity;
}
