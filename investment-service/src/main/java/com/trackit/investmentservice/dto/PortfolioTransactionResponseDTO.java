package com.trackit.investmentservice.dto;

import com.trackit.investmentservice.model.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

//Anything that happened on an account, for the list of all transactions
@Getter
@Setter
public class PortfolioTransactionResponseDTO {

    private String id;
    private String accountId;
    @Schema(implementation = TransactionType.class)
    private String type;
    private String date;

    //Deposits, interest and the account's own fees have none
    @Nullable private String instrumentId;
    @Nullable private String instrumentName;
    @Nullable private String ticker;

    //As they were that day, before any later split
    @Nullable private String quantity;
    @Nullable private String price;
    @Nullable private String priceCurrency;

    //What moved on the account, with fees and taxes. Always positive.
    private String amount;
    private String currency;
    //amount in the main currency, at the rate before the trade day
    @Nullable private String convertedAmount;
}
