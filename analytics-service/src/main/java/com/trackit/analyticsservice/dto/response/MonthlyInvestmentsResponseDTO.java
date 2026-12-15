package com.trackit.analyticsservice.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class MonthlyInvestmentsResponseDTO {

    private String currency;
    private List<AccountResponseDTO> accounts;
    private List<MonthDTO> months;      // oldest first, without gaps

    // Null amounts are unknown, not 0
    @Getter
    @Setter
    public static class MonthDTO {

        private String month;           // yyyy-MM
        private String deposits;
        private String withdrawals;
        private String invested;        // deposits minus withdrawals
        private String dividends;       // before tax
        private String interest;        // before tax
        private String fees;            // also those of trades, which realizedProfit already includes
        private String taxes;
        private String realizedProfit;
    }
}
