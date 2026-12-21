package com.trackit.investmentservice.dto;

import com.trackit.investmentservice.model.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;

import java.util.List;

/**
 * A buy or sale, with what it did to its account: the instrument's share of the account at the end of the day before
 * and of the trade's day, in percent to one decimal, and the whole split on both days. For social-service, which
 * turns it into a post. Shares are null when the value isn't known, as while an account is importing.
 */
public record TradeResponseDTO(String id, String date,
                               @Schema(implementation = TransactionType.class) String type,
                               //The account it was in, which the shares are of
                               String accountId,
                               String instrumentId, String instrumentName, @Nullable String ticker,
                               @Nullable String quantity,
                               @Nullable String percentBefore, @Nullable String percentAfter,
                               //Biggest first, empty when unknown
                               List<SplitShareResponseDTO> before, List<SplitShareResponseDTO> after,
                               @Nullable String cashBefore, @Nullable String cashAfter) {
}
