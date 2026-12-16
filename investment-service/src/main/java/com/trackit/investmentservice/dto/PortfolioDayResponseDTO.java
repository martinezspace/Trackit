package com.trackit.investmentservice.dto;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PortfolioDayResponseDTO {

    private String date;
    @Nullable private String value;
    //What it would be worth if nothing had been earned since the start of the period
    @Nullable private String withoutEarnings;
}
