package com.trackit.investmentservice.dto;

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
    private String instrumentTicker;
    private String isin;
    private String instrumentType;
    private String country;     //Null until someone fills it in, imports don't know it

    private String quantity;
    //More was sold than TrackIt knows was bought, so older transactions are missing. Usually 0.
    private String missingQuantity;

    //Everything here is in the account's currency
    private String currency;
    private String avgPurchasePrice;
    private String totalInvested;
    private String currentValue;
    private String unrealizedPnL;
    private String unrealizedPnlPct;
    private String realizedPnL;

    //Cost at the rate of each purchase, value at the newest rate
    private String totalInvestedPln;
    private String currentValuePln;
    private String unrealizedPnlPln;
    private String realizedPnlPln;

    //Latest price, in the currency the instrument trades in
    private String currentPrice;
    private String priceCurrency;
    private String priceDate;
    //MARKET, or TRADE when the newest known price is from your own last trade
    private String priceSource;
}
