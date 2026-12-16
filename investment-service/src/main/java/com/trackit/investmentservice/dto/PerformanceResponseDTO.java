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
    @Nullable private String change;      //putIn and earned together
    @Nullable private String changePct;   //Also null when it was worth nothing at the start
    @Nullable private String putIn;       //Minus what was taken out. For an instrument: bought, minus sold.
    @Nullable private String earned;
    @Nullable private String returnPct;   //earned, as a share of the money that was invested on average
    @Nullable private String dividends;   //After tax, already included in earned
}
