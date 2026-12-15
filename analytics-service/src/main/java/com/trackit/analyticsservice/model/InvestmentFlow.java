package com.trackit.analyticsservice.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

// What happened on an investment account on one day, in its currency. Null amounts are unknown, not 0.
public record InvestmentFlow(UUID accountId, LocalDate date, BigDecimal deposits, BigDecimal withdrawals,
                             BigDecimal dividends, BigDecimal interest, BigDecimal fees, BigDecimal taxes,
                             BigDecimal realizedProfit) {}
