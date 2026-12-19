package com.trackit.bankaccountservice.dto;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TransactionResponseDTO {

    private String id;
    private String accountId;
    private String userId;
    @Nullable private String externalId;           // null for manual transactions
    private String amount;               // always positive
    private String direction;            // INBOUND or OUTBOUND
    private String currency;
    private String bookingDate;          // yyyy-MM-dd
    @Nullable private String valueDate;            // yyyy-MM-dd, null if not provided
    @Nullable private String description;
    @Nullable private String merchantName;
    @Nullable private String counterpartyAccount;
    //The account's balance right after it, when the bank gave one
    @Nullable private String balanceAfter;
    @Nullable private String categoryId;           // null if uncategorized
    @Nullable private String categoryName;         // null if uncategorized - convenience field for UI
    private String categorizationStatus;
    private boolean manual;
    @Nullable private String notes;
    private String createdAt;
    private String updatedAt;
}