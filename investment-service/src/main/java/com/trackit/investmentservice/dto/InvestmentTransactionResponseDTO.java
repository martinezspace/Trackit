package com.trackit.investmentservice.dto;

import com.trackit.investmentservice.model.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class InvestmentTransactionResponseDTO {

    private String id;
    private String accountId;

    //Null for deposits, interest and account fees
    //Instrument details embedded - avoids second API call from frotnend
    @Nullable private String instrumentId;
    @Nullable private String instrumentName;
    @Nullable private String instrumentTicker;
    @Nullable private String isin;

    @Nullable private String externalId;
    @Schema(implementation = TransactionType.class)
    private String transactionType;

    @Nullable private String quantity;
    @Nullable private String price;
    @Nullable private String priceCurrency;
    private String amount;
    private String currency;

    //Both already included in amount
    @Nullable private String fee;
    @Nullable private String tax;
    @Nullable private String taxCurrency;
    private String transactionDate;
    @Nullable private String transactionTime;
    private boolean cancelled;
    private String createdAt;
}
