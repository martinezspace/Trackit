package com.trackit.investmentservice.dto;

import jakarta.annotation.Nullable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
public class AssetDaysResponseDTO {

    private String currency;
    private List<AssetDayResponseDTO> days;

    @Getter
    @Setter
    @AllArgsConstructor
    public static class AssetDayResponseDTO {
        private String date;
        //Null when an exchange rate is missing
        @Nullable private String value;
        //What it was worth when it first counted, such as the price paid. The rest of the value is growth.
        @Nullable private String putIn;
    }
}
