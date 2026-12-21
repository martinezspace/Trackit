package com.trackit.socialservice.dto.client;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

//What social-service reads of bank-account-service's /api/bank-balances. Mirrors BankBalancesResponseDTO by hand.
public record BankBalancesDTO(List<Day> days, List<Account> accounts) {

    public record Day(LocalDate date, BigDecimal balance) {
    }

    //The balance on the last day. Not counted when the bank never gave one.
    public record Account(UUID accountId, BigDecimal balance, boolean counted) {
    }
}
