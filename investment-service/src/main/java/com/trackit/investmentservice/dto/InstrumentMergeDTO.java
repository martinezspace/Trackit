package com.trackit.investmentservice.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class InstrumentMergeDTO {

    //The one that stays
    @NotNull(message = "Choose the instrument to merge into")
    private UUID intoInstrumentId;
}
