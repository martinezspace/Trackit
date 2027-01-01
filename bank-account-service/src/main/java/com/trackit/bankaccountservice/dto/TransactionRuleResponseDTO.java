package com.trackit.bankaccountservice.dto;

import jakarta.annotation.Nullable;
import com.trackit.bankaccountservice.model.RuleMatchField;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TransactionRuleResponseDTO {

    private String id;
    private String userId;
    private String name;
    @Schema(implementation = RuleMatchField.class)
    private String matchField;
    private String matchPattern;
    //INBOUND or OUTBOUND, null for either way
    @Nullable private String direction;
    @Nullable private String amountMin;    // null if no lower bound
    @Nullable private String amountMax;    // null if no upper bound
    private String categoryId;
    private String categoryName; // convenience field - avoids extra lookup on frontend
    private int priority;
    //How many transactions fit it and no rule before it
    private int payments;
    private boolean active;
    private String createdAt;
    private String updatedAt;
}