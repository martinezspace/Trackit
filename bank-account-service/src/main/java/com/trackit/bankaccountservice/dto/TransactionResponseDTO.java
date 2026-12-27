package com.trackit.bankaccountservice.dto;

import com.trackit.bankaccountservice.category.CategoryKind;
import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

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
    //Who it's with, cleaned of card numbers, amounts, shop numbers and towns. Null with nothing to go by.
    @Nullable private String payee;
    @Nullable private String counterpartyAccount;
    //The account's balance right after it, when the bank gave one
    @Nullable private String balanceAfter;
    @Nullable private String categoryId;           // null if uncategorized
    @Nullable private String categoryName;         // null if uncategorized - convenience field for UI
    @Nullable private String categoryCode;         // for the categories every user has, which the web app names
    //How it counts: SPENDING, INCOME, INVESTING or TRANSFER. Money received can be SPENDING, which it then lowers.
    @Schema(implementation = CategoryKind.class)
    private String kind;
    private String categorizationStatus;
    private boolean manual;
    @Nullable private String notes;
    //Never shown to a partner, also on an account shared with them
    private boolean personal;
    //What it pays back a part of. It then counts with that expense, in its month and category.
    @Nullable private RepaidExpenseResponseDTO repays;
    //What others paid back of this expense, in each currency. Empty when nobody did.
    private List<PaidBackResponseDTO> paidBack = List.of();
    private String createdAt;
    private String updatedAt;
}