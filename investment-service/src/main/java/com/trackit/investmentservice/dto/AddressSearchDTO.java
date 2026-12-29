package com.trackit.investmentservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AddressSearchDTO {

    @NotBlank(message = "Town is required")
    @Size(max = 100, message = "Town is too long")
    private String town;

    //Only a number where streets have no names
    @NotBlank(message = "Street and number are required")
    @Size(max = 150, message = "Street is too long")
    private String street;
}
