package com.trackit.bankaccountservice.dto;

import jakarta.annotation.Nullable;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

//What the user's bank accounts held each day of a period, together, in the main currency
@Getter
@Setter
public class BankBalancesResponseDTO {

    private String currency;
    private List<BalanceDayResponseDTO> days;
    private List<BalanceAccountResponseDTO> accounts;

    @Getter
    @Setter
    public static class BalanceDayResponseDTO {
        private String date;
        //Unknown when an amount couldn't be converted
        @Nullable
        private String balance;
    }

    @Getter
    @Setter
    public static class BalanceAccountResponseDTO {
        private String accountId;
        //On the last day, or unknown. Accounts whose balance the bank never gave aren't counted at all.
        @Nullable
        private String balance;
        private boolean counted;
    }
}
