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
    private boolean hasLogo;        //From /api/instruments/{id}/logo
    private boolean confirmed;      //False while type and country are only a guess

    //Same ticker at another broker. Only a question for the user, because different companies share tickers.
    private List<RelatedDTO> possibleDuplicates;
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
