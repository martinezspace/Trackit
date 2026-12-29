package com.trackit.investmentservice.dto;

import com.trackit.investmentservice.model.InstrumentType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

//An instrument the user traded, as they see it
@Getter
@Setter
public class UserInstrumentResponseDTO {

    private String id;
    private String name;
    @Nullable private String ticker;
    @Nullable private String isin;
    @Schema(implementation = InstrumentType.class)
    private String type;
    @Nullable private String country;         //Null when unknown
    @Nullable private String logoUrl;         //For the browser. Can still be a 404 when there is no logo.
    private boolean confirmed;      //False while type and country are only a guess
    private boolean onOki;          //Traded on an OKI, so the next one matters
    @Nullable private Boolean okiTaxFree;     //Counts towards the tax-free amount there. A guess at first, null when the user has to say.

    //Same ticker at another broker. Only a question for the user, because different companies share tickers.
    private List<RelatedDTO> possibleDuplicates;
    //Same ticker too, but the user confirmed both as separate. They can still change their mind.
    private List<RelatedDTO> keptSeparate;
    //Already merged into this one
    private List<RelatedDTO> merged;

    @Getter
    @Setter
    public static class RelatedDTO {

        private String id;
        private String name;
        @Nullable private String ticker;
        @Nullable private String isin;
    }
}
