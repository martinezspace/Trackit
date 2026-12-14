package com.trackit.investmentservice.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class InvestmentTransactionResponseDTO {

    private String id;
    private String accountId;

    //Null for deposits, interest and account fees
    //Instrument details embedded - avoids second API call from frotnend
    private String instrumentId;
    private String instrumentName;
    private String instrumentTicker;
    private String isin;

    private String externalId;
    private String transactionType;

    private String quantity;
    private String price;
    private String priceCurrency;
    private String amount;
    private String currency;

    //Both already included in amount
    private String fee;
    private String tax;
    private String taxCurrency;
    private String transactionDate;
    private String transactionTime;
    private boolean cancelled;
    private String createdAt;
}
