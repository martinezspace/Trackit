package com.trackit.analyticsservice.dto.client.investment;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FxRateDTO {

    private String currency;
    private String date;
    private String plnRate;
}
