package com.trackit.bankaccountservice.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class TransactionUpdateDTO {

    // All fields nullable - only provided fields are applied in the service

    // User can reassign the category - sets categorizationStatus to MANUAL
    private UUID categoryId;

    // User can correct the merchant name if bank description was unclear
    private String merchantName;

    private String notes;

    //Keep it from a partner, or let it go with its account again
    private Boolean personal;

    // With a new category: use it for every transaction from the same shop or person from now on, by adding a rule
    private boolean rememberForMerchant;
}