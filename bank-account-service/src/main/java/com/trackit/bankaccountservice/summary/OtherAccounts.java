package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.category.Categoriser;
import com.trackit.bankaccountservice.category.CategoryKind;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

//Finds accounts that look like the user's own but aren't in TrackIt, by the numbers in their transactions.
//Every question costs the user a moment, so only those whose answer would change something are asked: used in the last
//year, more than small change, and not a fixed-term deposit. Money going both ways without a category isn't asked
//about: tried on real transactions, nearly all of it was friends paying each other back.
public final class OtherAccounts {

    public enum Kind {
        //Its payments are own transfers already, but the money on it isn't counted
        MINE,
        //The same for investments
        INVESTING
    }

    static final int USED_WITHIN_MONTHS = 12;
    private static final BigDecimal SMALL_CHANGE = new BigDecimal("500");
    //Shorter ones are phone numbers and parts of card numbers
    private static final int SHORTEST = 14;

    //All transactions with one number, the oldest first
    public record Found(String number, Kind kind, List<Transaction> transactions) {

        public Map<String, List<Transaction>> byCurrency() {
            return transactions.stream().collect(Collectors.groupingBy(Transaction::getCurrency, TreeMap::new, Collectors.toList()));
        }
    }

    private OtherAccounts() {
    }

    //Takes all of the user's transactions. Settled numbers are their accounts and the ones they've answered about.
    //The largest sums first.
    static List<Found> find(Collection<Transaction> transactions, Set<String> settled, Set<String> deposits) {
        LocalDate newest = transactions.stream().map(Transaction::getBookingDate).max(Comparator.naturalOrder()).orElse(null);
        if (newest == null) return List.of();
        LocalDate since = newest.minusMonths(USED_WITHIN_MONTHS);

        return transactions.stream()
                .filter(transaction -> numberOf(transaction) != null)
                .collect(Collectors.groupingBy(OtherAccounts::numberOf))
                .entrySet().stream()
                .filter(entry -> !settled.contains(entry.getKey()) && !deposits.contains(entry.getKey()))
                .map(entry -> {
                    List<Transaction> all = entry.getValue().stream()
                            .sorted(Comparator.comparing(Transaction::getBookingDate)).toList();
                    return new Found(entry.getKey(), kindOf(all), all);
                })
                .filter(found -> found.kind() != null)
                .filter(found -> !found.transactions().getLast().getBookingDate().isBefore(since))
                .filter(found -> !isOneRoundTrip(found.transactions()))
                .filter(found -> total(found.transactions()).compareTo(SMALL_CHANGE) >= 0)
                .sorted(Comparator.comparing((Found found) -> total(found.transactions())).reversed()
                        .thenComparing(Found::number))
                .toList();
    }

    //What most of the money counts as. Null when it's ordinary spending or income, or has no category.
    static Kind kindOf(List<Transaction> transactions) {
        Map<CategoryKind, BigDecimal> sums = new EnumMap<>(CategoryKind.class);
        BigDecimal undecided = BigDecimal.ZERO;
        for (Transaction transaction : transactions) {
            if (transaction.getCategory() == null) undecided = undecided.add(transaction.getAmount());
            else sums.merge(CategoryKind.of(transaction.getCategory().getCode(),
                    transaction.getDirection() == TransactionDirection.INBOUND), transaction.getAmount(), BigDecimal::add);
        }
        BigDecimal most = sums.values().stream().max(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
        if (undecided.compareTo(most) > 0) return null;
        if (most.equals(sums.get(CategoryKind.TRANSFER))) return Kind.MINE;
        return most.equals(sums.get(CategoryKind.INVESTING)) ? Kind.INVESTING : null;
    }

    //Sent once and all of it back once, or only back once: a deposit that has ended, whatever the bank called it
    private static boolean isOneRoundTrip(List<Transaction> transactions) {
        if (transactions.size() > 2 || transactions.getLast().getDirection() != TransactionDirection.INBOUND) return false;
        Transaction first = transactions.getFirst();
        return transactions.size() == 1 || first.getDirection() == TransactionDirection.OUTBOUND
                && transactions.getLast().getAmount().compareTo(first.getAmount().multiply(Deposits.LEAST_BACK)) >= 0;
    }

    //In mixed currencies it's only good for putting the largest first
    private static BigDecimal total(List<Transaction> transactions) {
        return transactions.stream().map(Transaction::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    static String numberOf(Transaction transaction) {
        String number = Categoriser.compact(Objects.toString(transaction.getCounterpartyAccount(), ""));
        return number.length() < SHORTEST ? null : number;
    }
}
