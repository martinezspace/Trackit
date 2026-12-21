package com.trackit.socialservice.dto.client;

import java.time.LocalDate;
import java.util.List;

/**
 * What social-service reads of investment-service's /api/portfolio, which the web app's Profile reads too. Mirrors
 * its PortfolioResponseDTO by hand, so change both together. Amounts are null when unknown.
 */
public record PortfolioDTO(PerformanceDTO performance, List<Day> days, List<Account> accounts) {

    public record PerformanceDTO(java.math.BigDecimal value, java.math.BigDecimal putIn, java.math.BigDecimal earned,
                                 String returnPct, String priceReturnPct, String putInReturnPct,
                                 String pricePutInReturnPct, Long investedDays) {
    }

    public record Day(LocalDate date, java.math.BigDecimal value, java.math.BigDecimal withoutEarnings) {
    }

    public record Account(java.util.UUID accountId, PerformanceDTO performance, List<Holding> holdings,
                          java.math.BigDecimal cash) {
    }

    public record Holding(String instrumentId, String name, String ticker, PerformanceDTO performance) {
    }
}
