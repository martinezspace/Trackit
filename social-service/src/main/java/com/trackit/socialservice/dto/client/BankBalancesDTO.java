package com.trackit.socialservice.dto.client;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

//What social-service reads of bank-account-service's /api/bank-balances. Mirrors BankBalancesResponseDTO by hand.
public record BankBalancesDTO(List<Day> days) {

    public record Day(LocalDate date, BigDecimal balance) {
    }
}
