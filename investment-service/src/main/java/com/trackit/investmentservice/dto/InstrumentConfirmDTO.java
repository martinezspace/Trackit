package com.trackit.investmentservice.dto;

import com.trackit.investmentservice.model.InstrumentType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class InstrumentConfirmDTO {

    @NotNull(message = "Type is required")
    private InstrumentType type;

    //Nullable - the user may not know it
    @Pattern(regexp = "^[A-Z]{2}$", message = "Country must be a 2-letter code e.g. PL, DE")
    private String country;

    //Whether it counts towards the tax-free amount on an OKI. Nullable - an earlier answer
    //then stays, unless the type changes.
    private Boolean okiTaxFree;
}
