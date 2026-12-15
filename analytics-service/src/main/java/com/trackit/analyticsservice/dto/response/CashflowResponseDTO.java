package com.trackit.analyticsservice.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class CashflowResponseDTO {

    private String currency;
    private List<AccountResponseDTO> accounts;
    private List<MonthDTO> months;  // oldest first, without gaps

    // Null amounts are unknown, not 0
    @Getter
    @Setter
    public static class MonthDTO {

        private String month;       // yyyy-MM
        private String income;
        private String spending;
        private String net;         // negative when more was spent than came in
        private int transactionCount;
    }
}
