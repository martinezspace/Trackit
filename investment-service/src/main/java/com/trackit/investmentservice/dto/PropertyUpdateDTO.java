package com.trackit.investmentservice.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

//Everything about it, so what's missing is removed
@Getter
@Setter
public class PropertyUpdateDTO {

    @NotBlank(message = "Name is required")
    @Size(max = 100, message = "Name must not exceed 100 characters")
    private String name;

    @Valid
    private PlaceDTO place;

    @Positive(message = "Area must be above 0")
    @DecimalMax(value = "10000000", message = "Area is too big")
    private BigDecimal area;

    @NotNull(message = "Share is required")
    @DecimalMin(value = "0.01", message = "Share must be above 0")
    @DecimalMax(value = "100", message = "Share can't be above 100")
    private BigDecimal sharePct;

    private LocalDate soldOn;
}
