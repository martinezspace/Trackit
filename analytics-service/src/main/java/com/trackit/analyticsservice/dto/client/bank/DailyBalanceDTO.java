package com.trackit.analyticsservice.dto.client.bank;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DailyBalanceDTO {

    private String date;
    private String balance;
    private String currency;
}
