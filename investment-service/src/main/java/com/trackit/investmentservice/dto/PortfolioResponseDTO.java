package com.trackit.investmentservice.dto;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

//Chosen accounts together over a period. Every amount is in PLN.
@Getter
@Setter
public class PortfolioResponseDTO {

    private String currency;
    //The day the period is compared with. Null when nothing had happened yet.
    @Nullable private String from;
    private String to;
    private PerformanceResponseDTO performance;
    private List<PortfolioDayResponseDTO> days;
    private List<PortfolioAccountResponseDTO> accounts;
}
