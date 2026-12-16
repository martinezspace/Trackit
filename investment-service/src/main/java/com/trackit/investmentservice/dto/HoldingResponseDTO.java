package com.trackit.investmentservice.dto;

import com.trackit.investmentservice.model.InstrumentType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

//Null amounts are unknown, because a price or an exchange rate is missing
@Getter
@Setter
public class HoldingResponseDTO {
    private String accountId;

    //Instrument details embedded - avoids second API call from frontend
    private String instrumentId;
    private String instrumentName;
    @Nullable private String instrumentTicker;
    @Nullable private String isin;
    @Schema(implementation = InstrumentType.class)
    private String instrumentType;
    @Nullable private String country;     //Null when unknown

    private String quantity;
    //More was sold than TrackIt knows was bought, so older transactions are missing. Usually 0.
    private String missingQuantity;

    //Everything here is in the account's currency
    private String currency;
    @Nullable private String avgPurchasePrice;
    @Nullable private String totalInvested;
    @Nullable private String currentValue;
    @Nullable private String unrealizedPnL;
    @Nullable private String unrealizedPnlPct;
    @Nullable private String realizedPnL;

    //Cost at the rate of each purchase, value at the newest rate
    @Nullable private String totalInvestedPln;
    @Nullable private String currentValuePln;
    @Nullable private String unrealizedPnlPln;
    @Nullable private String realizedPnlPln;

    //Latest price, in the currency the instrument trades in
    @Nullable private String currentPrice;
    @Nullable private String priceCurrency;
    @Nullable private String priceDate;
    //MARKET, or TRADE when the newest known price is from your own last trade
    @Nullable private String priceSource;
}
