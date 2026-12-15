package com.trackit.analyticsservice.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class NetWorthResponseDTO {

    private String currency;
    private List<AccountResponseDTO> accounts;
    private List<DayDTO> days;      // oldest first, without gaps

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
