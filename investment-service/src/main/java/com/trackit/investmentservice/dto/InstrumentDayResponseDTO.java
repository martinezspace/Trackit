package com.trackit.investmentservice.dto;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

//In the currency the instrument trades in
@Getter
@Setter
public class InstrumentDayResponseDTO {

    private String date;
    @Nullable private String price;
    //What one share held that day cost on average, without fees. Null when nothing was held.
    @Nullable private String averagePrice;
}
