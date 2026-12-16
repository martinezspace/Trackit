package com.trackit.investmentservice.dto;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

//What happened on an account on one day, in its currency
//Null amounts are unknown, because an exchange rate or a purchase price is missing
@Getter
@Setter
public class AccountFlowResponseDTO {

    private String date;
    private String currency;
    @Nullable private String deposits;
    @Nullable private String withdrawals;
    @Nullable private String dividends;       //before tax
    @Nullable private String interest;        //before tax
    @Nullable private String fees;            //also those already included in the price of a trade
    @Nullable private String taxes;
    @Nullable private String realizedProfit;  //after the fees of both trades
}
