package com.trackit.analyticsservice.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

// Bank transactions of one day, category, currency and direction. No category means uncategorised.
public record CashflowEntry(UUID accountId, LocalDate date, boolean income, UUID categoryId, String categoryName,
                            String categoryColor, String currency, BigDecimal amount, int transactionCount) {}
