package com.trackit.bankaccountservice.dto;

import com.trackit.bankaccountservice.summary.OtherAccounts;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;

import java.util.List;

//An account the user's money goes to or comes from that TrackIt doesn't have
public record OtherAccountResponseDTO(
        String number,
        @Schema(implementation = OtherAccounts.Kind.class,
                description = "MINE: its payments count as the user's own transfers. INVESTING: they count as investing.")
        String kind,
        @Schema(description = "Who its payments are with, as most of them say") @Nullable String name,
        @Schema(description = "What its newest payment was for, to recognise it by") @Nullable String title,
        @Schema(description = "Read from the number, for well-known banks") @Nullable String bank,
        int count, String firstDate, String lastDate,
        List<MovedResponseDTO> moved) {

    //In one currency
    public record MovedResponseDTO(String currency, String sent, String received) {
    }
}
