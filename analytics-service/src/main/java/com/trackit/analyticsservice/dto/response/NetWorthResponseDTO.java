package com.trackit.analyticsservice.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class NetWorthResponseDTO {

    private String currency;
    private List<AccountDTO> accounts;
    private List<DayDTO> days;      // oldest first, without gaps

    // Shows how fresh and complete the numbers are
    @Getter
    @Setter
    public static class AccountDTO {

        private String id;
        private String name;
        private String source;      // INVESTMENT or BANK
        private String type;
        private String currency;
        private boolean closed;
        private String firstDate;   // the account isn't counted before this day, null if there is no value yet
        private String lastDate;    // later days use the value of this one, unless the account is closed
        private String latestValue; // in the account's currency, null if unknown
    }

    // Null amounts are unknown, not 0
    @Getter
    @Setter
    public static class DayDTO {

        private String date;
        private String investments;
        private String bank;
        private String netWorth;
    }
}
