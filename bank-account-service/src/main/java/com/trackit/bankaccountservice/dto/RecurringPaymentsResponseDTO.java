package com.trackit.bankaccountservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;

import java.util.List;

//Payments that come back every week, month, quarter or year, and what they cost. Null amounts have no rate.
public record RecurringPaymentsResponseDTO(
        String currency,
        @Schema(description = "What the ones still paid cost a year, in the main currency") @Nullable String perYear,
        List<RecurringPaymentResponseDTO> payments,
        @Schema(description = "Ones the user said aren't recurring") List<NotRecurringResponseDTO> hidden) {

    public record RecurringPaymentResponseDTO(
            @Schema(description = "The newest payment's id") String transactionId,
            String payee, @Nullable String categoryId, @Nullable String categoryCode,
            @Schema(allowableValues = {"WEEK", "MONTH", "QUARTER", "YEAR"}) String period,
            @Schema(description = "The newest payment, or the usual one for bills that vary") String amount, String currency,
            boolean varies,
            @Schema(description = "In the main currency, at the newest rate") @Nullable String perYear,
            @Schema(description = "The price before it changed, within the last year") @Nullable String before,
            @Nullable String changedOn,
            String since, String lastDate, @Schema(description = "When the next one is expected") String nextDate,
            boolean active) {
    }

    public record NotRecurringResponseDTO(String payee, String currency) {
    }
}
