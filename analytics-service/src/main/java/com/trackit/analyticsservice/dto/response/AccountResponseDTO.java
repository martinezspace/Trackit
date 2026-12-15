package com.trackit.analyticsservice.dto.response;

import lombok.Getter;
import lombok.Setter;

// Part of every response, to show which accounts it covers and how fresh they are
@Getter
@Setter
public class AccountResponseDTO {

    private String id;
    private String name;
    private String source;      // INVESTMENT or BANK
    private String type;
    private String currency;
    private boolean closed;
    private String firstDate;   // first day with a known history, null if there is no value yet
    private String lastDate;    // the newest value, so an old date means the account is out of date
    private String latestValue; // in the account's currency, null if unknown
}
