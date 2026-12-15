package com.trackit.analyticsservice.dto.client.investment;

import lombok.Getter;
import lombok.Setter;

// One investment account on one day, in its currency. Null amounts are unknown, not 0.
@Getter
@Setter
public class InvestmentFlowDTO {

    private String date;
    private String deposits;
    private String withdrawals;
    private String dividends;
    private String interest;
    private String fees;
    private String taxes;
    private String realizedProfit;
}
