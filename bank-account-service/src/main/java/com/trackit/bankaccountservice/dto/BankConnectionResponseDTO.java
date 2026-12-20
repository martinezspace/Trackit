package com.trackit.bankaccountservice.dto;

import com.trackit.bankaccountservice.model.ConnectionStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class BankConnectionResponseDTO {
    private String id;
    private String bankName;
    private String country;
    @Schema(implementation = ConnectionStatus.class)
    private String status;
    //When the consent the user gave the bank ends
    @Nullable private String consentExpiresAt;
    @Nullable private String lastSyncedAt;
    //Why the last sync failed, for the user
    @Nullable private String lastError;
    private String createdAt;
}
