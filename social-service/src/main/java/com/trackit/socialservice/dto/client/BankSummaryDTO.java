package com.trackit.socialservice.dto.client;

import java.math.BigDecimal;
import java.util.List;

//What social-service reads of bank-account-service's /api/bank-summary. Mirrors BankSummaryResponseDTO by hand.
public record BankSummaryDTO(List<Account> accounts, List<Flow> flows) {

    public record Account(String accountId) {
    }

    //kind is SPENDING, INCOME, INVESTING or TRANSFER, direction INBOUND or OUTBOUND
    public record Flow(String kind, String direction, BigDecimal amount) {
    }
}
