package com.trackit.investmentservice.dto;

import com.trackit.investmentservice.model.AccountType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class InvestmentAccountResponseDTO {
    private String id;
    @Schema(implementation = AccountType.class)
    private String accountType;
    private String brokerName;
    private String displayName;
    @Nullable private String accountNumber;
    private String currency;
    private boolean active;
    //The last day it counts on, while it's closed
    @Nullable private String closedOn;
    @Nullable private String notes;
    private String createdAt;
}
