package com.trackit.bankaccountservice.budget;

import com.trackit.bankaccountservice.category.CategoryKind;
import com.trackit.bankaccountservice.dto.BudgetResponseDTO;
import com.trackit.bankaccountservice.dto.BudgetResponseDTO.BudgetLimitResponseDTO;
import com.trackit.bankaccountservice.dto.BudgetSpendingResponseDTO;
import com.trackit.bankaccountservice.dto.BudgetSpendingResponseDTO.CategorySpendingResponseDTO;
import com.trackit.bankaccountservice.dto.BudgetUpdateDTO;
import com.trackit.bankaccountservice.exception.ResourceNotFoundException;
import com.trackit.bankaccountservice.fx.MainCurrency;
import com.trackit.bankaccountservice.fx.Rates;
import com.trackit.bankaccountservice.fx.RatesClient;
import com.trackit.bankaccountservice.model.BudgetLimit;
import com.trackit.bankaccountservice.model.BudgetPeriodChoice;
import com.trackit.bankaccountservice.repository.BudgetLimitRepository;
import com.trackit.bankaccountservice.repository.BudgetPeriodRepository;
import com.trackit.bankaccountservice.repository.CategoryRepository;
import com.trackit.bankaccountservice.summary.SpendingPace;
import com.trackit.bankaccountservice.summary.SpendingPace.Pace;
import com.trackit.bankaccountservice.summary.SpendingPace.Spending;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The user's limits per category. They count all of their accounts, and hold for earlier periods too: only today's
 * limits are kept, and unspent money doesn't carry over.
 */
@Service
@RequiredArgsConstructor
public class BudgetService {

    private final BudgetPeriodRepository periodRepository;
    private final BudgetLimitRepository limitRepository;
    private final CategoryRepository categoryRepository;
    private final SpendingPace spendingPace;
    private final RatesClient ratesClient;
    private final Clock clock;

    //The period that day is in, or today's
    @Transactional(readOnly = true)
    public BudgetResponseDTO budget(UUID userId, LocalDate on, String currency) {
        String main = MainCurrency.of(currency);
        LocalDate today = LocalDate.now(clock);
        LocalDate day = on == null ? today : on;
        BudgetPeriod period = periodRepository.findById(userId)
                .map(choice -> new BudgetPeriod(choice.getKind(), choice.getStartDay())).orElse(BudgetPeriod.CALENDAR_MONTH);
        List<BudgetLimit> limits = limitRepository.findByUserId(userId);
        if (limits.isEmpty()) {
            BudgetPeriod.Dates dates = period.on(day);
            return new BudgetResponseDTO(period.kind().name(), period.startDay(), dates.from().toString(),
                    dates.to().toString(), main, List.of());
        }
        Spending spending = spendingPace.spending(userId, List.of(), period, day, main, false);
        Rates rates = limits.stream().allMatch(limit -> limit.getCurrency().equals(main)) ? Rates.none()
                : ratesClient.since(today.minusDays(14));
        return new BudgetResponseDTO(period.kind().name(), period.startDay(), spending.dates().from().toString(),
                spending.dates().to().toString(), main, limits.stream().map(limit -> {
                    Pace pace = spending.of(limit.getCategoryId());
                    return new BudgetLimitResponseDTO(limit.getCategoryId().toString(),
                            money(rates.convertNow(limit.getAmount(), limit.getCurrency(), main).orElse(null)),
                            money(pace.spent()), money(pace.usuallyLeft()));
                }).toList());
    }

    //For a budget kept somewhere else, such as a household's
    public BudgetSpendingResponseDTO spending(UUID userId, Collection<UUID> accountIds, BudgetPeriod period, LocalDate on,
                                              String currency, boolean withoutPersonal) {
        String main = MainCurrency.of(currency);
        Spending spending = spendingPace.spending(userId, accountIds, period, on, main, withoutPersonal);
        return new BudgetSpendingResponseDTO(spending.dates().from().toString(), spending.dates().to().toString(), main,
                spending.byCategory().entrySet().stream().map(entry -> toDTO(entry.getKey(), entry.getValue())).toList(),
                toDTO(null, spending.nothingSpent()));
    }

    @Transactional
    public void save(UUID userId, BudgetUpdateDTO request) {
        String currency = MainCurrency.of(request.currency());
        BudgetPeriod period = new BudgetPeriod(request.period(), request.startDay());
        Set<UUID> categories = new HashSet<>();
        for (BudgetUpdateDTO.Limit limit : request.limits()) {
            if (!categories.add(limit.categoryId())) throw new IllegalArgumentException("A category can have only one limit");
            boolean forSpending = categoryRepository.findById(limit.categoryId())
                    .filter(category -> category.isUsableBy(userId))
                    .map(category -> CategoryKind.of(category, true) == CategoryKind.SPENDING)
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + limit.categoryId()));
            if (!forSpending) throw new IllegalArgumentException("Only spending can have a limit");
        }

        BudgetPeriodChoice choice = new BudgetPeriodChoice();
        choice.setUserId(userId);
        choice.setKind(period.kind());
        choice.setStartDay(period.startDay());
        periodRepository.save(choice);

        //Written before the new ones, which can be for the same categories
        limitRepository.deleteAllInBatch(limitRepository.findByUserId(userId));
        limitRepository.saveAll(request.limits().stream().map(limit -> {
            BudgetLimit saved = new BudgetLimit();
            saved.setUserId(userId);
            saved.setCategoryId(limit.categoryId());
            saved.setAmount(limit.amount());
            saved.setCurrency(currency);
            return saved;
        }).toList());
    }

    private static CategorySpendingResponseDTO toDTO(UUID categoryId, Pace pace) {
        return new CategorySpendingResponseDTO(categoryId == null ? null : categoryId.toString(), money(pace.spent()),
                money(pace.usuallyLeft()));
    }

    private static String money(BigDecimal amount) {
        return amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
