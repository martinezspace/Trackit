package com.trackit.investmentservice.dto;

import com.trackit.investmentservice.model.InstrumentType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

//Everything of one kind held at the end of the period, such as all ETFs, as the user calls them
@Getter
@Setter
public class PortfolioKindResponseDTO {

    @Schema(implementation = InstrumentType.class)
    private String instrumentType;
    private PerformanceResponseDTO performance;
}
