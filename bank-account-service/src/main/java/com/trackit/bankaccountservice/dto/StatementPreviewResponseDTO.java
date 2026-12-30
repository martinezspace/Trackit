package com.trackit.bankaccountservice.dto;

import com.trackit.tables.FileMatchResponseDTO;
import jakarta.annotation.Nullable;

import java.util.List;

/**
 * What would be imported from a statement, with its columns matched this way. Nothing is saved.
 *
 * @param count      how many payments there would be, of which rows has the first
 * @param leftOut    how many rows the user left out, or that aren't settled yet
 * @param issueCount how many rows couldn't be read, of which issues has the first
 * @param currency   the account's, or what the file says a new one's would be
 */
public record StatementPreviewResponseDTO(FileMatchResponseDTO file, int count, List<PaymentRowResponseDTO> rows, int leftOut,
                                          int issueCount, List<PaymentIssueResponseDTO> issues, String currency) {

    /** @param amount below zero when money left the account */
    public record PaymentRowResponseDTO(int rowNumber, String date, String amount, @Nullable String description,
                                        @Nullable String otherParty, @Nullable String balance) {
    }

    public record PaymentIssueResponseDTO(int rowNumber, String reason) {
    }
}
