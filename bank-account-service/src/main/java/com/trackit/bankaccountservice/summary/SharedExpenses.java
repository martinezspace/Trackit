package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.category.CategoryKind;
import com.trackit.bankaccountservice.category.SystemCategory;
import com.trackit.bankaccountservice.fx.Rates;
import com.trackit.bankaccountservice.fx.RatesClient;
import com.trackit.bankaccountservice.model.Category;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Expenses that look shared: a larger one, and several people sending money around that time. It's only a guess for
 * the user to confirm, so nothing counts differently because of it. The rules for what's worth asking are only here.
 */
@Component
@RequiredArgsConstructor
class SharedExpenses {

    private static final String PLN = "PLN";
    //Below that a wrong month hardly shows, and asking would take more time than it's worth
    private static final BigDecimal LEAST_COST = new BigDecimal("500");
    private static final int DAYS_BEFORE = 45;
    private static final int DAYS_AFTER = 30;
    //One person's share. Less is something else, and more is rarely from a friend.
    private static final BigDecimal LEAST_SHARE = new BigDecimal("0.10");
    private static final BigDecimal MOST_SHARE = new BigDecimal("0.60");
    //One payment of it, which may be in parts. Smaller ones around that time are for a pizza.
    private static final BigDecimal LEAST_PAYMENT = new BigDecimal("0.02");
    //Friends pay around the same time. Money on scattered days is for different things.
    private static final int DAYS_APART = 10;
    //Someone who often sends that much is an employer or family
    private static final int OFTEN = 2;
    //Never split with friends
    private static final Set<String> NOT_SHARED = Set.of(SystemCategory.TAXES.name(), SystemCategory.FEES.name());

    private final TransactionRepository repository;
    private final RatesClient ratesClient;
    private final Clock clock;

    record Shared(Transaction expense, List<Transaction> payments, int people) {}

    private record Payment(Transaction transaction, String person, BigDecimal worth) {}

    /** Of the last year, the largest first. A payment is suggested for one expense only. */
    List<Shared> find(UUID userId) {
        LocalDate since = LocalDate.now(clock).minusYears(1);
        List<Transaction> all = repository.findSince(userId, since.minusDays(DAYS_BEFORE));
        List<Transaction> received = all.stream().filter(SharedExpenses::mayBeFromAFriend).toList();
        List<Transaction> spent = all.stream().filter(each -> !each.getBookingDate().isBefore(since) && mayBeShared(each)).toList();
        if (received.isEmpty() || spent.isEmpty()) return List.of();

        Rates rates = ratesFor(received, spent);
        List<Payment> payments = received.stream()
                .map(each -> new Payment(each, person(each), worth(each, rates)))
                .filter(each -> each.worth() != null).toList();
        Set<UUID> taken = new HashSet<>();
        List<Shared> found = new ArrayList<>();
        spent.stream().filter(each -> worth(each, rates) != null && worth(each, rates).compareTo(LEAST_COST) >= 0)
                .sorted(Comparator.comparing((Transaction each) -> worth(each, rates)).reversed()
                        .thenComparing(Transaction::getBookingDate).thenComparing(Transaction::getId))
                .forEach(expense -> {
                    Shared shared = shared(expense, worth(expense, rates),
                            payments.stream().filter(each -> !taken.contains(each.transaction().getId())).toList());
                    //What was already answered isn't asked again, but its payments aren't offered for a smaller one either
                    if (shared == null) return;
                    shared.payments().forEach(each -> taken.add(each.getId()));
                    if (!expense.isRepaymentsAnswered()) found.add(shared);
                });
        return found;
    }

    private static Shared shared(Transaction expense, BigDecimal cost, List<Payment> payments) {
        BigDecimal least = cost.multiply(LEAST_SHARE);
        BigDecimal most = cost.multiply(MOST_SHARE);
        LocalDate from = expense.getBookingDate().minusDays(DAYS_BEFORE);
        LocalDate to = expense.getBookingDate().plusDays(DAYS_AFTER);
        Map<Boolean, List<Payment>> byTime = payments.stream().collect(Collectors.partitioningBy(each ->
                !each.transaction().getBookingDate().isBefore(from) && !each.transaction().getBookingDate().isAfter(to)));
        Map<String, Long> often = byTime.get(false).stream().filter(each -> each.worth().compareTo(least) >= 0)
                .collect(Collectors.groupingBy(Payment::person, Collectors.counting()));

        List<List<Payment>> people = byTime.get(true).stream()
                //The shop itself sending money back is a refund
                .filter(each -> !each.person().equals(person(expense)))
                .filter(each -> each.worth().compareTo(cost.multiply(LEAST_PAYMENT)) >= 0)
                .collect(Collectors.groupingBy(Payment::person)).entrySet().stream()
                .filter(each -> often.getOrDefault(each.getKey(), 0L) < OFTEN)
                .map(Map.Entry::getValue)
                .filter(each -> total(each).compareTo(least) >= 0 && total(each).compareTo(most) <= 0).toList();
        List<Payment> together = people.stream().flatMap(List::stream).toList();
        //Money filed as a refund may be a share too, but by itself it's no sign of one
        List<Payment> signs = together.stream().filter(each -> !isRefund(each.transaction())).toList();
        boolean aroundTheSameTime = signs.stream().anyMatch(one -> signs.stream().anyMatch(other ->
                !one.person().equals(other.person()) && Math.abs(ChronoUnit.DAYS.between(
                        one.transaction().getBookingDate(), other.transaction().getBookingDate())) <= DAYS_APART));
        if (!aroundTheSameTime || total(together).compareTo(cost) > 0) return null;
        return new Shared(expense, together.stream().map(Payment::transaction).toList(), people.size());
    }

    private static boolean mayBeFromAFriend(Transaction transaction) {
        if (transaction.getDirection() != TransactionDirection.INBOUND || transaction.getRepays() != null) return false;
        Category category = transaction.getCategory();
        return category == null || isRefund(transaction) || CategoryKind.of(category, true) == CategoryKind.SPENDING;
    }

    private static boolean isRefund(Transaction transaction) {
        return transaction.getCategory() != null
                && SystemCategory.REFUNDS.name().equals(transaction.getCategory().getCode());
    }

    private static boolean mayBeShared(Transaction transaction) {
        Category category = transaction.getCategory();
        return transaction.getDirection() == TransactionDirection.OUTBOUND
                && CategoryKind.of(category, false) == CategoryKind.SPENDING
                && (category == null || category.getCode() == null || !NOT_SHARED.contains(category.getCode()));
    }

    private static String person(Transaction transaction) {
        String name = transaction.getPayee() != null ? transaction.getPayee() : transaction.getCounterpartyAccount();
        return name == null ? transaction.getId().toString() : name.toLowerCase(Locale.ROOT);
    }

    private static BigDecimal total(List<Payment> payments) {
        return payments.stream().map(Payment::worth).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    //Compared in PLN, whichever currency the user looks at, so that the same expenses are suggested
    private static BigDecimal worth(Transaction transaction, Rates rates) {
        return rates.convertOn(transaction.getAmount(), transaction.getCurrency(), PLN, transaction.getBookingDate())
                .orElse(null);
    }

    private Rates ratesFor(List<Transaction> received, List<Transaction> spent) {
        List<Transaction> both = new ArrayList<>(received);
        both.addAll(spent);
        return both.stream().filter(each -> !each.getCurrency().equals(PLN)).map(Transaction::getBookingDate)
                //A few days earlier, because a weekend's rate is the one before it
                .min(Comparator.naturalOrder()).map(first -> ratesClient.since(first.minusDays(7))).orElse(Rates.none());
    }
}
