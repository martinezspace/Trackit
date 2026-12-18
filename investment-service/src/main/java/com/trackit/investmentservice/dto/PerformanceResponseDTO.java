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
    @Nullable private String moneyWeightedPct;   //Counting when money went in (XIRR), from investedFrom to the end
    @Nullable private String investedFrom;   //The first day with money in it, for returns per year
    @Nullable private String dividends;   //After tax, already included in earned
    @Nullable private String taxes;       //Taken by the broker, such as tax withheld from dividends
}
