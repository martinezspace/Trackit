package com.trackit.bankaccountservice.summary;

import com.trackit.bankaccountservice.budget.BudgetPeriod;
import com.trackit.bankaccountservice.budget.BudgetPeriod.Dates;
import com.trackit.bankaccountservice.category.CategoryKind;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.model.BankAccount;
import com.trackit.bankaccountservice.repository.BankAccountRepository;
import com.trackit.bankaccountservice.repository.TransactionRepository;
import com.trackit.bankaccountservice.summary.FlowReader.Flow;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * What was spent in each category in one period of a budget, and what usually is still spent in it by its end. That's
 * the average of the periods before it, from the same day on. A plain pace would be wrong for most: rent paid on the
 * first day isn't spent thirty times more.
 */
@Component
@RequiredArgsConstructor
public class SpendingPace {

    //Enough to be usual, and short enough to follow what changed
    private static final int PERIODS_BEFORE = 3;

    private final BankAccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final FlowReader flowReader;
    private final Clock clock;

    //spent is null when a rate is missing. usuallyLeft too, and when there's no period before it to go by. It's 0 for a
    //period that's over.
    public record Pace(BigDecimal spent, BigDecimal usuallyLeft) {}

    //By category, and null is without one
    public record Spending(Dates dates, Map<UUID, Pace> byCategory, Pace nothingSpent) {

        public Pace of(UUID categoryId) {
            return byCategory.getOrDefault(categoryId, nothingSpent);
        }
    }

    //No accounts means all of them
    @Transactional(readOnly = true)
    public Spending spending(UUID userId, Collection<UUID> accountIds, BudgetPeriod period, LocalDate on, String main,
                             boolean withoutPersonal) {
        LocalDate today = LocalDate.now(clock);
        Dates dates = period.on(on);
        boolean over = dates.to().isBefore(today);
        List<BankAccount> accounts = chosen(userId, accountIds);
        LocalDate firstKnown = accounts.isEmpty() ? null : transactionRepository
                .findFirstBookingDate(accounts.stream().map(BankAccount::getId).toList()).orElse(null);

        List<Dates> before = new ArrayList<>();
        Dates earlier = dates;
        for (int i = 0; i < PERIODS_BEFORE && !over && firstKnown != null; i++) {
            earlier = period.before(earlier);
            //Only what's known in full
            if (earlier.from().isBefore(firstKnown)) break;
            before.add(earlier);
        }

        LocalDate from = before.isEmpty() ? dates.from() : before.getLast().from();
        List<Flow> flows = flowReader.read(accounts, from, dates.to(), main, withoutPersonal).all().stream()
                .filter(flow -> flow.kind() == CategoryKind.SPENDING).toList();
        long passed = ChronoUnit.DAYS.between(dates.from(), today);

        Set<UUID> categories = new HashSet<>();
        flows.forEach(flow -> categories.add(flow.categoryId()));
        Map<UUID, Pace> paces = new HashMap<>();
        for (UUID category : categories) {
            List<Flow> own = flows.stream().filter(flow -> Objects.equals(flow.categoryId(), category)).toList();
            List<BigDecimal> rests = before.stream()
                    .map(each -> sum(own, day -> day.isAfter(each.from().plusDays(passed)) && !day.isAfter(each.to()))).toList();
            paces.put(category, new Pace(sum(own, day -> !day.isBefore(dates.from())), over ? BigDecimal.ZERO : average(rests)));
        }
        return new Spending(dates, paces, new Pace(BigDecimal.ZERO, over || !before.isEmpty() ? BigDecimal.ZERO : null));
    }

    private List<BankAccount> chosen(UUID userId, Collection<UUID> accountIds) {
        List<BankAccount> owned = accountRepository.findByUserId(userId);
        if (accountIds == null || accountIds.isEmpty()) return owned;
        List<BankAccount> chosen = owned.stream().filter(account -> accountIds.contains(account.getId())).toList();
        if (chosen.size() < new HashSet<>(accountIds).size()) throw new ResourceNotFoundException("Account not found");
        return chosen;
    }

    //More money back than spent isn't less than nothing spent
    private static BigDecimal sum(List<Flow> flows, Predicate<LocalDate> days) {
        BigDecimal sum = BigDecimal.ZERO;
        for (Flow flow : flows) {
            if (!days.test(flow.day())) continue;
            if (flow.amount() == null) return null;
            sum = sum.add(flow.amount());
        }
        return sum.max(BigDecimal.ZERO);
    }

    private static BigDecimal average(List<BigDecimal> amounts) {
        if (amounts.isEmpty() || amounts.contains(null)) return null;
        return amounts.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(amounts.size()), 2, RoundingMode.HALF_UP);
    }
}
