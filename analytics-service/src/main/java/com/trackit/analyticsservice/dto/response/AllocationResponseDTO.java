package com.trackit.analyticsservice.dto.response;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class AllocationResponseDTO {

    private String currency;
    private String total;               // null if one of the values is unknown
    private List<AccountResponseDTO> accounts;
    private List<ItemDTO> items;        // largest first

    // One instrument on one account. The web app groups these by type, currency, country or account.
    @Getter
    @Setter
    public static class ItemDTO {

        private String accountId;
        private String instrumentId;    // null for cash
        private String name;            // null for cash
        private String type;            // STOCK, ETF, BOND, FUND, OTHER or CASH
        private String country;         // null if unknown
        private String currency;        // the one it trades in
        private String priceDate;       // an old one means the value is out of date
        private String value;           // in the display currency, null if unknown
        private String percent;         // of the total, null if that is unknown
    }
}
