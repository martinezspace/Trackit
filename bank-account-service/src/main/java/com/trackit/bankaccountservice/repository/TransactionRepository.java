package com.trackit.bankaccountservice.repository;

import com.trackit.bankaccountservice.category.CategoryKind;
import com.trackit.bankaccountservice.category.SystemCategory;

import com.trackit.bankaccountservice.model.CategorizationStatus;
import com.trackit.bankaccountservice.model.CategoryType;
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
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, UUID>, JpaSpecificationExecutor<Transaction> {

    // Ownership check - always verify transaction belongs to this user before any operation
    Optional<Transaction> findByIdAndUserId(UUID id, UUID userId);

    // Idempotency check during import - prevents duplicate transactions from the bank
    Optional<Transaction> findByAccountIdAndExternalId(UUID accountId, String externalId);

    //Transactions from statement files, which a bank's own may repeat
    List<Transaction> findByAccount_IdAndBatchIsNotNullAndBookingDateGreaterThanEqual(UUID accountId, LocalDate from);

    //What came from the bank itself, to compare with a statement file
    List<Transaction> findByAccount_IdAndBatchIsNullAndManualFalseAndBookingDateBetween(UUID accountId, LocalDate from, LocalDate to);

    //The same with other files too, for a file whose rows can't be told apart in another way
    List<Transaction> findByAccount_IdAndManualFalseAndBookingDateBetween(UUID accountId, LocalDate from, LocalDate to);

    //What an account already has, so an import can skip it
    @Query("SELECT t.externalId FROM Transaction t WHERE t.account.id = :accountId AND t.externalId IS NOT NULL")
    Set<String> findExternalIds(UUID accountId);

    // Filtered list - all params optional, null means no filter applied
    // Only the filters in use become part of the query, because Postgres rejects ":from IS NULL OR ..."
    // Always newest first, with id as tie-breaker so same-day rows can't repeat or go missing between pages
    default Page<Transaction> findFiltered(UUID userId, TransactionFilter filter, Pageable pageable) {

        Specification<Transaction> filters = (transaction, query, cb) -> {
            List<Predicate> conditions = new ArrayList<>();
            conditions.add(cb.equal(transaction.get("userId"), userId));
            if (filter.accountIds() != null && !filter.accountIds().isEmpty()) {
                conditions.add(transaction.get("account").get("id").in(filter.accountIds()));
            }
            if (filter.categoryId() != null) {
                conditions.add(cb.equal(transaction.get("category").get("id"), filter.categoryId()));
            }
            if (filter.uncategorised()) {
                conditions.add(cb.isNull(transaction.get("category")));
                conditions.add(cb.isNull(transaction.get("repays")));
            }
            if (filter.withoutPersonal()) {
                conditions.add(cb.or(cb.isNull(transaction.get("household")), cb.isTrue(transaction.get("household"))));
            }
            if (filter.kinds() != null && !filter.kinds().isEmpty()) {
                conditions.add(cb.or(filter.kinds().stream().map(kind -> kind(transaction, cb, kind)).toArray(Predicate[]::new)));
            }
            if (filter.direction() != null) conditions.add(cb.equal(transaction.get("direction"), filter.direction()));
            if (filter.search() != null && !filter.search().isBlank()) {
                String words = "%" + filter.search().strip().toLowerCase(java.util.Locale.ROOT)
                        .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                List<Predicate> found = new ArrayList<>(List.of(
                        cb.like(cb.lower(transaction.get("merchantName")), words, '\\'),
                        cb.like(cb.lower(transaction.get("payee")), words, '\\'),
                        cb.like(cb.lower(transaction.get("description")), words, '\\')));
                AmountSearch.of(filter.search()).ifPresent(amounts -> found.add(cb.and(
                        cb.greaterThanOrEqualTo(transaction.get("amount"), amounts.from()),
                        cb.lessThanOrEqualTo(transaction.get("amount"), amounts.to()))));
                conditions.add(cb.or(found.toArray(Predicate[]::new)));
            }
            LocalDate from = filter.from();
            LocalDate to = filter.to();
            BigDecimal minAmount = filter.minAmount();
            BigDecimal maxAmount = filter.maxAmount();
            if (from != null) conditions.add(cb.greaterThanOrEqualTo(transaction.get("bookingDate"), from));
            if (to != null) conditions.add(cb.lessThanOrEqualTo(transaction.get("bookingDate"), to));
            if (minAmount != null) conditions.add(cb.greaterThanOrEqualTo(transaction.get("amount"), minAmount));
            if (maxAmount != null) conditions.add(cb.lessThanOrEqualTo(transaction.get("amount"), maxAmount));
            return cb.and(conditions.toArray(Predicate[]::new));
        };

        return findAll(filters, PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by("bookingDate", "id").descending()));
    }

    //The same as CategoryKind.of. What pays back an expense is left out, because it counts with that expense.
    private static Predicate kind(jakarta.persistence.criteria.Root<Transaction> transaction,
                                  jakarta.persistence.criteria.CriteriaBuilder cb, CategoryKind kind) {
        var category = transaction.join("category", jakarta.persistence.criteria.JoinType.LEFT);
        //Never null, so that "not" works for transactions without a category and for the user's own ones
        var code = cb.coalesce(category.<String>get("code"), "");
        Predicate special = code.in(SystemCategory.OWN_TRANSFER.name(), SystemCategory.INVESTING.name());
        Predicate forSpending = cb.and(cb.isNotNull(category.get("id")), cb.or(
                cb.equal(category.get("type"), CategoryType.DEBIT), cb.equal(code, SystemCategory.FAMILY_FRIENDS.name())));
        Predicate income = cb.and(cb.equal(transaction.get("direction"), TransactionDirection.INBOUND), cb.not(forSpending));
        Predicate ordinary = cb.and(cb.not(special), cb.isNull(transaction.get("repays")));
        return switch (kind) {
            case TRANSFER -> cb.equal(code, SystemCategory.OWN_TRANSFER.name());
            case INVESTING -> cb.equal(code, SystemCategory.INVESTING.name());
            case INCOME -> cb.and(ordinary, income);
            case SPENDING -> cb.and(ordinary, cb.not(income));
        };
    }

    List<Transaction> findByUserId(UUID userId);

    //Still to sort. What pays back an expense goes with it and needs no category.
    List<Transaction> findByUserIdAndCategoryIsNullAndRepaysIsNull(UUID userId);

    List<Transaction> findByRepays_Id(UUID expenseId);

    //What others paid back of these expenses, whichever account it came to
    List<Transaction> findByRepays_IdIn(Collection<UUID> expenseIds);

    //The same for every expense of these accounts in a period, whenever it was paid back
    @Query("SELECT t FROM Transaction t JOIN FETCH t.repays e WHERE e.account.id IN :accountIds "
            + "AND e.bookingDate BETWEEN :from AND :to")
    List<Transaction> findRepaymentsOf(Collection<UUID> accountIds, LocalDate from, LocalDate to);

    List<Transaction> findByUserIdAndDirectionAndRepaysIsNullAndBookingDateBetween(UUID userId,
            TransactionDirection direction, LocalDate from, LocalDate to);

    @Query("SELECT t FROM Transaction t LEFT JOIN FETCH t.category WHERE t.userId = :userId AND t.bookingDate >= :from")
    List<Transaction> findSince(UUID userId, LocalDate from);

    List<Transaction> findByAccount_IdInAndBookingDateBetween(Collection<UUID> accountIds, LocalDate from, LocalDate to);

    @Modifying
    @Query("DELETE FROM Transaction t WHERE t.account.id = :accountId")
    void deleteByAccountId(UUID accountId);

    @Query("SELECT MIN(t.bookingDate) FROM Transaction t WHERE t.account.id IN :accountIds")
    java.util.Optional<java.time.LocalDate> findFirstBookingDate(java.util.Collection<UUID> accountIds);

    //Leaves them to be categorised again
    @Modifying
    @Query("UPDATE Transaction t SET t.category = null, "
            + "t.categorizationStatus = com.trackit.bankaccountservice.model.CategorizationStatus.UNCATEGORIZED "
            + "WHERE t.category.id = :categoryId")
    void forgetCategory(UUID categoryId);

    @Query("SELECT DISTINCT t.userId FROM Transaction t")
    List<UUID> findUserIds();

    // What the bank itself reported, used to work out past balances
    List<Transaction> findByAccount_IdAndManualFalseAndBookingDateLessThanEqual(UUID accountId, LocalDate date);

    // Used by rule re-application - fetch all uncategorized transactions for a user
    Page<Transaction> findByUserIdAndCategorizationStatus(
            UUID userId, CategorizationStatus status, Pageable pageable);
}