package com.trackit.investmentservice.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

//An address found by the lookup, sent back as it was. In metres of the grid Polish registers use (EPSG:2180).
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PlaceDTO {

    @NotBlank(message = "Address is required")
    @Size(max = 300, message = "Address is too long")
    private String address;

    @NotNull(message = "The place of the address is missing")
    @DecimalMin(value = "100000", message = "The address must be in Poland")
    @DecimalMax(value = "900000", message = "The address must be in Poland")
    private String north;

    @NotNull(message = "The place of the address is missing")
    @DecimalMin(value = "100000", message = "The address must be in Poland")
    @DecimalMax(value = "900000", message = "The address must be in Poland")
    private String east;
}
