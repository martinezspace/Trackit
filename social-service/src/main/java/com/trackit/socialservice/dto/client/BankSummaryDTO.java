package com.trackit.socialservice.dto.client;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

//What social-service reads of bank-account-service's /api/bank-summary. Mirrors BankSummaryResponseDTO by hand.
public record BankSummaryDTO(List<Account> accounts, List<Flow> flows) {

    public record Account(String accountId) {
    }

    //kind is SPENDING, INCOME, INVESTING or TRANSFER, direction INBOUND or OUTBOUND. Money back in SPENDING is negative,
    //so adding up gives what was spent.
    public record Flow(String kind, String direction, BigDecimal amount, UUID categoryId, int count) {
    }
}
