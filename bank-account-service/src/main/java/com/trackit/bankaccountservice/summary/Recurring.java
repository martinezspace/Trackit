package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.category.CategoryKind;
import com.trackit.bankaccountservice.category.SystemCategory;
import com.trackit.bankaccountservice.model.Transaction;
import com.trackit.bankaccountservice.model.TransactionDirection;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Subscriptions, bills and other payments that come back every week, month, quarter or year. They're worked out from
 * the transactions: the same payee, at even distances, for about the same amount. A shop someone often goes to isn't
 * one, even when some of its visits happen to be a month apart. The rules are only here.
 */
final class Recurring {

    enum Period {
        WEEK(1, 52, 4), MONTH(5, 12, 3), QUARTER(7, 4, 3), YEAR(10, 1, 2);

        //Weekends and holidays move a payment by a few days, and it then returns to its own day
        final int daysOff;
        final int perYear;
        final int leastPayments;

        Period(int daysOff, int perYear, int leastPayments) {
            this.daysOff = daysOff;
            this.perYear = perYear;
            this.leastPayments = leastPayments;
        }

        LocalDate after(LocalDate day, int periods) {
            return switch (this) {
                case WEEK -> day.plusWeeks(periods);
                case MONTH -> day.plusMonths(periods);
                case QUARTER -> day.plusMonths(3L * periods);
                case YEAR -> day.plusYears(periods);
            };
        }

        private boolean fits(LocalDate first, LocalDate day, int periods) {
            return Math.abs(ChronoUnit.DAYS.between(after(first, periods), day)) <= daysOff;
        }
    }

    /** Amounts are in the payments' currency. {@code before} is the price until {@code changedOn}, when it changed. */
    record Found(String payee, String currency, Period period, List<Transaction> payments, BigDecimal amount,
                 BigDecimal before, LocalDate changedOn, LocalDate next, boolean active) {

        LocalDate last() {
            return payments.getLast().getBookingDate();
        }
    }

    //People go there again and again without having agreed to pay
    private static final Set<String> VISITS = Set.of(SystemCategory.GROCERIES.name(), SystemCategory.EATING_OUT.name(),
            SystemCategory.CASH.name());
    //Their amount depends on what was used
    private static final Set<String> VARYING = Set.of(SystemCategory.BILLS.name(), SystemCategory.HOUSING.name());

    //Two amounts, as the smaller one's share of the larger one
    private static final BigDecimal SAME = new BigDecimal("0.95");
    private static final BigDecimal NEW_PRICE = new BigDecimal("0.70");
    private static final BigDecimal VARYING_LEAST = new BigDecimal("0.40");
    //A payment can be a few days late before it counts as ended
    private static final int LATE_DAYS = 7;

    private Recurring() {}

    static String nameOf(String payee) {
        return payee.toLowerCase(Locale.ROOT);
    }

    /** The ones still paid first, then by what they cost a year. Ones that ended over a year ago are left out. */
    static List<Found> find(Collection<Transaction> transactions, LocalDate today) {
        //When the newest transactions are missing, nothing has ended because of it
        LocalDate known = transactions.stream().map(Transaction::getBookingDate).max(Comparator.naturalOrder())
                .filter(day -> day.isBefore(today)).orElse(today);

        List<List<Transaction>> chains = new ArrayList<>();
        List<Period> periods = new ArrayList<>();
        transactions.stream().filter(Recurring::mayRecur)
                .collect(Collectors.groupingBy(each -> nameOf(each.getPayee()) + " " + each.getCurrency()))
                .values().forEach(same -> {
                    List<Transaction> payments = same.stream().sorted(Comparator.comparing(Transaction::getBookingDate)
                            .thenComparing(Transaction::getId)).toList();
                    Set<Transaction> used = new HashSet<>();
                    for (Period period : Period.values()) {
                        for (Transaction first : payments) {
                            if (used.contains(first)) continue;
                            List<Transaction> chain = follow(first, payments, used, period);
                            if (!isRegular(chain, payments, used, period)) continue;
                            used.addAll(chain);
                            chains.add(chain);
                            periods.add(period);
                        }
                    }
                });
        joinRenamed(chains, periods);

        List<Found> found = new ArrayList<>();
        for (int i = 0; i < chains.size(); i++) found.add(describe(chains.get(i), periods.get(i), known));
        return found.stream().filter(each -> each.active() || each.last().isAfter(known.minusYears(1)))
                .sorted(Comparator.comparing(Found::active).reversed().thenComparing(Found::last, Comparator.reverseOrder())
                        .thenComparing(Found::payee)).toList();
    }

    private static boolean mayRecur(Transaction transaction) {
        return transaction.getDirection() == TransactionDirection.OUTBOUND && transaction.getPayee() != null
                && transaction.getAmount().signum() > 0
                && CategoryKind.of(transaction.getCategory(), false) == CategoryKind.SPENDING
                && !VISITS.contains(code(transaction));
    }

    //From one payment to the next one a period later, or two when one was missed
    private static List<Transaction> follow(Transaction first, List<Transaction> payments, Set<Transaction> used, Period period) {
        List<Transaction> chain = new ArrayList<>(List.of(first));
        int missed = 0;
        int periods = 0;
        while (true) {
            Transaction last = chain.getLast();
            periods++;
            Optional<Transaction> next = next(first, last, payments, used, period, periods);
            if (next.isEmpty() && period != Period.YEAR && missed < 1 + chain.size() / 4) {
                periods++;
                next = next(first, last, payments, used, period, periods);
                missed++;
            }
            if (next.isEmpty()) return chain;
            chain.add(next.get());
        }
    }

    //Counted from the first payment, so that days which drift further each time don't pass for the same one
    private static Optional<Transaction> next(Transaction first, Transaction last, List<Transaction> payments,
                                              Set<Transaction> used, Period period, int periods) {
        BigDecimal least = VARYING.contains(code(last)) ? VARYING_LEAST : NEW_PRICE;
        return payments.stream().filter(each -> !used.contains(each))
                .filter(each -> each.getBookingDate().isAfter(last.getBookingDate())
                        && period.fits(first.getBookingDate(), each.getBookingDate(), periods))
                .filter(each -> alike(last.getAmount(), each.getAmount()).compareTo(least) >= 0)
                .max(Comparator.comparing((Transaction each) -> alike(last.getAmount(), each.getAmount()))
                        .thenComparing(Transaction::getBookingDate, Comparator.reverseOrder()));
    }

    private static boolean isRegular(List<Transaction> chain, List<Transaction> payments, Set<Transaction> used, Period period) {
        if (chain.size() < period.leastPayments) return false;
        boolean varying = VARYING.contains(code(chain.getLast()));
        boolean subscription = SystemCategory.SUBSCRIPTIONS.name().equals(code(chain.getLast()));
        if (!varying) {
            int changes = 0;
            for (int i = 1; i < chain.size(); i++) {
                if (alike(chain.get(i - 1).getAmount(), chain.get(i).getAmount()).compareTo(SAME) < 0) changes++;
            }
            //A few payments are only a sign when they're the same, unless it's known to be a subscription
            int allowed = subscription && chain.size() > 2 ? Math.max(1, chain.size() / 6) : chain.size() / 6;
            if (changes > allowed) return false;
        }
        List<Transaction> others = payments.stream().filter(each -> !chain.contains(each) && !used.contains(each)).toList();
        //Mostly paid at other times, so it's a habit rather than something agreed. Bills and app stores can have extras.
        if (!subscription && !varying && others.size() > chain.size() / 2) return false;

        LocalDate from = chain.getFirst().getBookingDate();
        LocalDate to = chain.getLast().getBookingDate();
        long alikeBetween = others.stream()
                .filter(each -> !each.getBookingDate().isBefore(from) && !each.getBookingDate().isAfter(to))
                .filter(each -> varying || chain.stream().anyMatch(member ->
                        alike(member.getAmount(), each.getAmount()).compareTo(SAME) >= 0)).count();
        return alikeBetween * 3 <= chain.size();
    }

    //The same subscription, after the bank or the company started to write its name differently
    private static void joinRenamed(List<List<Transaction>> chains, List<Period> periods) {
        for (int later = 0; later < chains.size(); later++) {
            for (int earlier = 0; earlier < chains.size(); earlier++) {
                if (earlier == later || periods.get(earlier) != periods.get(later)) continue;
                Transaction last = chains.get(earlier).getLast();
                Transaction first = chains.get(later).getFirst();
                if (!periods.get(later).fits(last.getBookingDate(), first.getBookingDate(), 1) || !last.getCurrency().equals(first.getCurrency())
                        || !code(last).equals(code(first)) || last.getAmount().compareTo(first.getAmount()) != 0) continue;
                List<Transaction> together = new ArrayList<>(chains.get(earlier));
                together.addAll(chains.get(later));
                chains.set(later, together);
                chains.remove(earlier);
                periods.remove(earlier);
                joinRenamed(chains, periods);
                return;
            }
        }
    }

    static boolean varies(Found found) {
        return VARYING.contains(code(found.payments().getLast()));
    }

    private static Found describe(List<Transaction> chain, Period period, LocalDate known) {
        Transaction last = chain.getLast();
        BigDecimal amount = last.getAmount();
        BigDecimal before = null;
        LocalDate changedOn = null;
        if (VARYING.contains(code(last))) {
            List<Transaction> year = chain.subList(Math.max(0, chain.size() - period.perYear), chain.size());
            amount = year.stream().map(Transaction::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add)
                    .divide(BigDecimal.valueOf(year.size()), 2, RoundingMode.HALF_UP);
        } else {
            for (int i = chain.size() - 2; i >= 0 && before == null; i--) {
                if (alike(chain.get(i).getAmount(), amount).compareTo(SAME) >= 0) continue;
                before = chain.get(i).getAmount();
                changedOn = chain.get(i + 1).getBookingDate();
            }
            //An old change isn't news
            if (changedOn != null && changedOn.isBefore(known.minusYears(1))) before = null;
        }
        boolean active = !known.isAfter(period.after(last.getBookingDate(), 1).plusDays(period.daysOff + LATE_DAYS));
        return new Found(last.getPayee(), last.getCurrency(), period, chain, amount, before, before == null ? null : changedOn,
                period.after(last.getBookingDate(), 1), active);
    }

    private static BigDecimal alike(BigDecimal one, BigDecimal other) {
        return one.min(other).divide(one.max(other), MathContext.DECIMAL32);
    }

    private static String code(Transaction transaction) {
        return transaction.getCategory() == null || transaction.getCategory().getCode() == null ? ""
                : transaction.getCategory().getCode();
    }
}
