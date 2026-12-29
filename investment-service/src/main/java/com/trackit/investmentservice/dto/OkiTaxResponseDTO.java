package com.trackit.investmentservice.dto;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

//An estimate of the yearly tax on all of the user's OKIs together, also those that weren't chosen (OkiTax).
//If the average stays what it is so far. In PLN as the law says, only the tax is in the main currency.
@Getter
@Setter
public class OkiTaxResponseDTO {

    @Nullable private String tax;
    //0.85 for 0.85%. Null when the year's rate isn't announced yet.
    @Nullable private String ratePct;
    @Nullable private String averageValue;
    //The part of the average that can be tax-free, before the limit
    @Nullable private String taxFreeValue;
    private String taxFreeLimit;
    //Counted as taxed until the user says whether they are
    private List<UndecidedResponseDTO> undecided;

    @Getter
    @Setter
    public static class UndecidedResponseDTO {

        private String instrumentId;
        private String name;
    }
}
