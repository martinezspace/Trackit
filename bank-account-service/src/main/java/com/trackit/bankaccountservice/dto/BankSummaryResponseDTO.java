package com.trackit.bankaccountservice.dto;

import com.trackit.bankaccountservice.category.CategoryKind;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

//The chosen accounts over whole months, in the main currency. Null amounts are unknown, because a rate is missing.
@Getter
@Setter
public class BankSummaryResponseDTO {

    private String currency;
    private String from;
    private String to;
    //Today's balance, at today's rate. Unknown when a balance is.
    @Nullable private String balance;
    private List<SummaryAccountResponseDTO> accounts;
    //Per month and category, only where something happened
    private List<SummaryFlowResponseDTO> flows;
    //The day of the chosen accounts' first transaction, for a period that covers all of it
    @Nullable
    private String firstDate;

    @Getter
    @Setter
    public static class SummaryAccountResponseDTO {
        private String accountId;
        @Nullable private String balance;
    }

    @Getter
    @Setter
    public static class SummaryFlowResponseDTO {
        //yyyy-MM
        private String month;
        @Nullable private String categoryId;
        @Schema(implementation = CategoryKind.class)
        private String kind;
        //INBOUND or OUTBOUND. Investing and transfers have both.
        private String direction;
        //Positive, except for money back in SPENDING: INBOUND there is negative, so that adding up gives what was spent.
        //It never lowers a category below 0: the rest is INCOME in the same category.
        @Nullable private String amount;
        //Without payments that pay back an expense, which are counted with it. 0 for that rest, when
        //its transactions are counted in SPENDING.
        private int count;
    }
}
