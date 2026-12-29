package com.trackit.investmentservice.dto;

import com.trackit.investmentservice.property.PropertyType;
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

@Getter
@Setter
public class PropertyCreateDTO {

    @NotNull(message = "Type is required")
    private PropertyType type;

    @NotBlank(message = "Name is required")
    @Size(max = 100, message = "Name must not exceed 100 characters")
    private String name;

    @Valid
    private PlaceDTO place;

    @Positive(message = "Area must be above 0")
    @DecimalMax(value = "10000000", message = "Area is too big")
    private BigDecimal area;

    //How much of it is the user's, in percent. All of it when missing.
    @DecimalMin(value = "0.01", message = "Share must be above 0")
    @DecimalMax(value = "100", message = "Share can't be above 100")
    private BigDecimal sharePct;

    //What the whole of it cost and when, if the user remembers. Only both together say something.
    private LocalDate boughtOn;

    @Positive(message = "Price must be above 0")
    @DecimalMax(value = "10000000000", message = "Price is too high")
    private BigDecimal boughtFor;

    //What the whole of it is worth today, for what TrackIt can't estimate
    @Positive(message = "Value must be above 0")
    @DecimalMax(value = "10000000000", message = "Value is too high")
    private BigDecimal value;
}
