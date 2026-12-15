package com.trackit.analyticsservice.dto.client.investment;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class HoldingDTO {

    private String instrumentId;
    private String instrumentName;
    private String instrumentType;
    private String country;         // null when unknown
    private String quantity;        // 0 for shares that were sold completely
    private String currentValue;    // in the account's currency, null when a price or rate is missing
    private String priceCurrency;
    private String priceDate;
}
