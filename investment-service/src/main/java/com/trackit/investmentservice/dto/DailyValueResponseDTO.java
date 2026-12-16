package com.trackit.investmentservice.dto;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

//One account on one day, in the account's currency
//Null amounts are unknown, because a price, an exchange rate or older transactions are missing
@Getter
@Setter
public class DailyValueResponseDTO {

    private String date;
    private String currency;

    @Nullable private String securities;
    @Nullable private String cash;
    @Nullable private String total;

    //Everything paid in so far, minus everything taken out. Growth minus this is what the investments earned.
    @Nullable private String netDeposits;

    //The oldest price used that day. Far from the date means securities is only an estimate.
    @Nullable private String oldestPriceDate;
}
