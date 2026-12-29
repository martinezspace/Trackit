package com.trackit.investmentservice.dto;

import com.trackit.investmentservice.bonds.BondKind;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

//What a treasury bond pays, and what the held ones would bring if they were given back today, in the main currency
@Getter
@Setter
public class BondDetailsResponseDTO {

    private String series;
    @Schema(implementation = BondKind.class)
    private String kind;
    private String boughtOn;
    private String maturesOn;
    @Schema(implementation = BondKind.BasedOn.class)
    private String basedOn;
    private boolean paysOut;
    @Nullable private String ratePct;       //Now, for a whole year. Null when it isn't known yet, or it's paid back.
    @Nullable private String rateUntil;     //The day the next period begins, or it's paid back
    @Nullable private String marginPct;
    //Null when they can't be given back today: in the first 7 days, the last 20, or when none are held
    @Nullable private String feeIfRedeemed;
    @Nullable private String taxIfRedeemed;
    @Nullable private String amountIfRedeemed;  //After the fee and the tax
}
