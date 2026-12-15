package com.trackit.investmentservice.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

//An instrument the user traded, as they see it
@Getter
@Setter
public class UserInstrumentResponseDTO {

    private String id;
    private String name;
    private String ticker;
    private String isin;
    private String type;
    private String country;         //Null when unknown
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
        private String ticker;
        private String isin;
    }
}
