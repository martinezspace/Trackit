package com.trackit.investmentservice.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
public class PropertyValueCreateDTO {

    @NotNull(message = "Date is required")
    private LocalDate date;

    @NotNull(message = "Value is required")
    @Positive(message = "Value must be above 0")
    @DecimalMax(value = "10000000000", message = "Value is too high")
    private BigDecimal value;
}
