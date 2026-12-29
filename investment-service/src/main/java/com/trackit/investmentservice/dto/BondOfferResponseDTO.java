package com.trackit.investmentservice.dto;

import com.trackit.investmentservice.bonds.BondKind;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

//One series sold in a month. The rates are null in its first days, until the Ministry of Finance publishes them.
@Getter
@Setter
public class BondOfferResponseDTO {

    private String series;
    @Schema(implementation = BondKind.class)
    private String kind;
    private int months;
    private String maturesOn;
    @Schema(implementation = BondKind.BasedOn.class)
    private String basedOn;             //What the interest follows after the first period
    private boolean paysOut;            //Interest is paid after each period, not with the bond at the end
    @Nullable private String ratePct;   //In the first period, for a whole year
    @Nullable private String marginPct; //Added to what the interest follows, later
    @Nullable private String exchangePrice;
}
