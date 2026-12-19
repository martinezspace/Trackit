package com.trackit.bankaccountservice.repository;

import com.trackit.bankaccountservice.model.CategorizationStatus;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, UUID>, JpaSpecificationExecutor<Transaction> {

    // Ownership check - always verify transaction belongs to this user before any operation
    Optional<Transaction> findByIdAndUserId(UUID id, UUID userId);

    // Idempotency check during import - prevents duplicate transactions from Tink
    Optional<Transaction> findByAccountIdAndExternalId(UUID accountId, String externalId);

    //What an account already has, so an import can skip it
    @Query("SELECT t.externalId FROM Transaction t WHERE t.account.id = :accountId AND t.externalId IS NOT NULL")
    Set<String> findExternalIds(UUID accountId);

    // Filtered list - all params optional, null means no filter applied
    // Only the filters in use become part of the query, because Postgres rejects ":from IS NULL OR ..."
    // Always newest first, with id as tie-breaker so same-day rows can't repeat or go missing between pages
    default Page<Transaction> findFiltered(
            UUID userId, UUID accountId, UUID categoryId, TransactionDirection direction,
            LocalDate from, LocalDate to, BigDecimal minAmount, BigDecimal maxAmount,
            Pageable pageable) {

        Specification<Transaction> filters = (transaction, query, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            conditions.add(cb.equal(transaction.get("userId"), userId));
            if (accountId != null) conditions.add(cb.equal(transaction.get("account").get("id"), accountId));
            if (categoryId != null) conditions.add(cb.equal(transaction.get("category").get("id"), categoryId));
            if (direction != null) conditions.add(cb.equal(transaction.get("direction"), direction));
            if (from != null) conditions.add(cb.greaterThanOrEqualTo(transaction.get("bookingDate"), from));
            if (to != null) conditions.add(cb.lessThanOrEqualTo(transaction.get("bookingDate"), to));
            if (minAmount != null) conditions.add(cb.greaterThanOrEqualTo(transaction.get("amount"), minAmount));
            if (maxAmount != null) conditions.add(cb.lessThanOrEqualTo(transaction.get("amount"), maxAmount));
            return cb.and(conditions.toArray(Predicate[]::new));
        };

        return findAll(filters, PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by("bookingDate", "id").descending()));
    }

    // What the bank itself reported, used to work out past balances
    List<Transaction> findByAccount_IdAndManualFalseAndBookingDateLessThanEqual(UUID accountId, LocalDate date);

    // Used by rule re-application - fetch all uncategorized transactions for a user
    Page<Transaction> findByUserIdAndCategorizationStatus(
            UUID userId, CategorizationStatus status, Pageable pageable);
}