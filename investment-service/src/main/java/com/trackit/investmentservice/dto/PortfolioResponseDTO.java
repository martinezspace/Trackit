package com.trackit.investmentservice.dto;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

//Chosen accounts together over a period. Every amount is in the main currency, named in currency.
@Getter
@Setter
public class PortfolioResponseDTO {

    private String currency;
    //The day the period is compared with. Null when nothing had happened yet.
    @Nullable private String from;
    private String to;
    private PerformanceResponseDTO performance;
    //An estimate of Belka tax for the calendar year of to, on accounts taxed each year (BelkaTax)
    @Nullable private String taxToPay;
    private List<PortfolioDayResponseDTO> days;
    private List<PortfolioAccountResponseDTO> accounts;
    //What is held at the end, by kind. Cash is apart.
    private List<PortfolioKindResponseDTO> kinds;
    //Waiting at the brokers at the end. Null when unknown.
    @Nullable private String cash;
}
