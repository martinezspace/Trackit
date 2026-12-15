package com.trackit.investmentservice.dto;

import lombok.Getter;
import lombok.Setter;

//What happened on an account on one day, in its currency
//Null amounts are unknown, because an exchange rate or a purchase price is missing
@Getter
@Setter
public class AccountFlowResponseDTO {

    private String date;
    private String currency;
    private String deposits;
    private String withdrawals;
    private String dividends;       //before tax
    private String interest;        //before tax
    private String fees;            //also those already included in the price of a trade
    private String taxes;
    private String realizedProfit;  //after the fees of both trades
}
