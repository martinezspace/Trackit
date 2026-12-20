package com.trackit.investmentservice.dto;

import com.trackit.investmentservice.model.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

//A trade, a dividend, or a tax or fee that came with one
@Getter
@Setter
public class InstrumentTransactionResponseDTO {

    private String id;
    private String accountId;
    @Schema(implementation = TransactionType.class)
    private String type;
    private String date;

    //As they were that day, before any later split
    @Nullable private String quantity;
    @Nullable private String price;
    @Nullable private String priceCurrency;

    //What moved on the account, with fees and taxes. Always positive.
    private String amount;
    private String currency;
    //amount in the main currency, at the rate before the trade day
    @Nullable private String convertedAmount;
    //The main currency for one unit of currency. Null when they're the same, or when the rate is unknown.
    @Nullable private String exchangeRate;

    //Both already included in amount
    @Nullable private String fee;
    @Nullable private String tax;
    @Nullable private String taxCurrency;

    //Only for purchases: how much the price changed until now
    @Nullable private String priceChangePct;

    //The file it came from
    @Nullable private String importId;

    //For a sale: what it earned over what was paid for those shares, in the main currency. Null when the purchase isn't known.
    @Nullable private String saleProfit;
}
