package com.trackit.bankaccountservice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class DailyBalanceResponseDTO {

    private String date;        // yyyy-MM-dd
    private String balance;     // at the end of that day, negative for debt
    private String currency;
}
