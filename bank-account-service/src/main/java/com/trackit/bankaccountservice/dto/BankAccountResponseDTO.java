package com.trackit.bankaccountservice.dto;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class BankAccountResponseDTO {

    private String id;
    @Nullable private String connectionId;
    private String userId;
    @Nullable private String externalAccountId;
    @Nullable private String iban;
    private String displayName;     //resolved in mapper - falls back to name if null
    private String name;
    private String currency;
    @Nullable private String accountType;     //null if not provided by bank
    @Nullable private String currentBalance;  //null if not yet fetched
    @Nullable private String availableBalance;//null if not yet fetched
    @Nullable private String balanceUpdatedAt;//null if balance never fetched
    private boolean active;
    @Nullable private String closedOn;  //yyyy-MM-dd, for a closed account
    private String createdAt;
    private String updatedAt;
}
