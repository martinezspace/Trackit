package com.trackit.bankaccountservice.repository;

import com.trackit.bankaccountservice.category.CategoryKind;
import com.trackit.bankaccountservice.model.TransactionDirection;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

//Every part is optional. No accounts means all of them, and no kinds every kind. withoutPersonal is for what a partner is shown.
public record TransactionFilter(List<UUID> accountIds, UUID categoryId, boolean uncategorised, List<CategoryKind> kinds,
                                TransactionDirection direction, String search, LocalDate from,
                                LocalDate to, BigDecimal minAmount, BigDecimal maxAmount, boolean withoutPersonal) {
}
