package com.trackit.investmentservice.dto;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

//What something was worth at the end of a period and how it got there, in PLN
//Null amounts are unknown, because a price, an exchange rate or older transactions are missing
@Getter
@Setter
public class PerformanceResponseDTO {

    @Nullable private String value;
    @Nullable private String putIn;       //Minus what was taken out. For an instrument: bought, minus sold.
    @Nullable private String earned;      //How much the value changed, without putIn
    @Nullable private String returnPct;   //Time-weighted, with dividends
    @Nullable private String priceReturnPct;  //Time-weighted, as if the dividends had never been paid
    @Nullable private String moneyWeightedPct;   //Counting when money went in (XIRR), over the days with money in
    @Nullable private String priceMoneyWeightedPct;  //The same, as if the dividends had never been paid
    @Nullable private Long investedDays;   //How many days of the period had money in them, for returns per year
    @Nullable private String dividends;   //After tax, already included in earned
    @Nullable private String taxes;       //Taken by the broker, such as tax withheld from dividends
}
