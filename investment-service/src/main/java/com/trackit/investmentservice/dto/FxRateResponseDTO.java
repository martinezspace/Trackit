package com.trackit.investmentservice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FxRateResponseDTO {

    private String currency;
    private String date;
    private String plnRate;     //PLN for one unit of the currency
}
