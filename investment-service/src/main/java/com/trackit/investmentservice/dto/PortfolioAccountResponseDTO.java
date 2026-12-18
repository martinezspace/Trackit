package com.trackit.investmentservice.dto;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class PortfolioAccountResponseDTO {

    private String accountId;
    private PerformanceResponseDTO performance;
    @Nullable private String paidInThisYear;    //In the calendar year of the period's end, in PLN, for yearly limits
    @Nullable private String cash;
    //Amounts are unknown until the import is done
    private boolean importing;
    //Amounts are unknown until older files are imported
    private boolean missingOlderTransactions;
    //The value on evenly spread days, for a small chart. Days with an unknown value are left out.
    private List<String> trend;
    private List<PortfolioHoldingResponseDTO> holdings;
}
