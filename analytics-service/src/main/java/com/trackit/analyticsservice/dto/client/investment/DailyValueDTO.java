package com.trackit.analyticsservice.dto.client.investment;

import lombok.Getter;
import lombok.Setter;

// One investment account on one day. Null amounts are unknown, not 0.
@Getter
@Setter
public class DailyValueDTO {

    private String date;
    private String currency;
    private String securities;
    private String cash;
    private String total;
    private String netDeposits;
    private String oldestPriceDate;
}
