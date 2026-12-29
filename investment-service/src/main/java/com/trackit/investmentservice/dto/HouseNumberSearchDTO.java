package com.trackit.investmentservice.dto;

import jakarta.annotation.Nullable;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class HouseNumberSearchDTO {

    @NotNull(message = "Town is required")
    @Pattern(regexp = "\\d{7}", message = "There's no such town")
    private String townId;

    //Missing where streets have no names
    @Nullable
    @Pattern(regexp = "\\d{5}", message = "There's no such street")
    private String streetId;
}
