package com.trackit.investmentservice.dto;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

//Bonds of one series bought together. Amounts are in zł.
@Getter
@Setter
public class BondPurchaseResponseDTO {

    private String id;
    private String instrumentId;
    private String series;
    private String boughtOn;
    private String maturesOn;
    private int quantity;
    private int held;                   //What's left after giving some back early, 0 once they're paid back
    @Nullable private String ratePct;   //Now, for a whole year. Null when it isn't known yet.
    @Nullable private String value;     //Of those held, before tax. The last one known, while the rate isn't.
}
