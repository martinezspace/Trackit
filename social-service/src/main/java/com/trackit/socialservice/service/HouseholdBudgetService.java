package com.trackit.socialservice.service;

import com.trackit.socialservice.client.OwnerDataClient;
import com.trackit.socialservice.dto.HouseholdBudgetResponseDTO;
import com.trackit.socialservice.dto.HouseholdBudgetResponseDTO.HouseholdLimitResponseDTO;
import com.trackit.socialservice.dto.HouseholdBudgetUpdateDTO;
import com.trackit.socialservice.dto.client.BudgetSpendingDTO;
import com.trackit.socialservice.dto.client.CategoryDTO;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.model.HouseholdBudget;
import com.trackit.socialservice.model.Partnership;
import com.trackit.socialservice.repository.HouseholdBudgetRepository;
import com.trackit.socialservice.repository.PartnershipRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The budget two partners keep for household costs. Only the limits are stored. What was spent is asked for each time,
 * from the accounts shared with their payments, the same ones as the household's costs.
 */
@Service
@RequiredArgsConstructor
public class HouseholdBudgetService {

    private static final int MOST_LIMITS = 200;

    private final PartnershipRepository partnershipRepository;
    private final HouseholdBudgetRepository repository;
    private final HouseholdAccounts accounts;
    private final HouseholdCategories categories;
    private final OwnerDataClient owners;
    private final Clock clock;

    //One person's spending, with what their categories are called in a household
    private record Part(BudgetSpendingDTO spending, Map<UUID, CategoryDTO> categories) {

        List<BudgetSpendingDTO.Spending> of(String key) {
            List<BudgetSpendingDTO.Spending> found = spending.categories().stream()
                    .filter(each -> each.categoryId() != null && categories.containsKey(each.categoryId())
                            && HouseholdCategories.keyOf(categories.get(each.categoryId())).equals(key)).toList();
            return found.isEmpty() ? List.of(spending.nothingSpent()) : found;
        }
    }

    //For the period that day is in, or today's. Currency is only for a budget that isn't there yet.
    public HouseholdBudgetResponseDTO budget(UUID viewerId, LocalDate on, String currency) {
        HouseholdBudget budget = repository.findById(partnershipOf(viewerId).getId()).orElse(null);
        if (budget == null) {
            return new HouseholdBudgetResponseDTO(HouseholdBudget.Period.MONTH.name(), 1, null, null,
                    NumbersService.mainCurrency(currency), List.of());
        }
        List<Part> parts = new ArrayList<>();
        if (!budget.getLimits().isEmpty()) {
            LocalDate day = on == null ? LocalDate.now(clock) : on;
            for (HouseholdAccounts.Banks each : accounts.payments(viewerId)) {
                parts.add(new Part(HouseholdAccounts.ask("Spending", () -> owners.sharedSpending(each.userId(), each.ids(),
                        budget.getPeriod().name(), budget.getStartDay(), day, budget.getCurrency())), categories.of(each.userId())));
            }
        }
        return new HouseholdBudgetResponseDTO(budget.getPeriod().name(), budget.getStartDay(),
                parts.isEmpty() ? null : parts.getFirst().spending().from().toString(),
                parts.isEmpty() ? null : parts.getFirst().spending().to().toString(), budget.getCurrency(),
                budget.getLimits().entrySet().stream().sorted(Map.Entry.comparingByKey(Comparator.naturalOrder()))
                        .map(entry -> toDTO(entry.getKey(), entry.getValue(), parts)).toList());
    }

    @Transactional
    public void save(UUID userId, HouseholdBudgetUpdateDTO request) {
        UUID partnershipId = partnershipOf(userId).getId();
        if (request.period() == null || request.limits() == null || request.limits().size() > MOST_LIMITS) {
            throw new IllegalArgumentException("Choose a month or a week, and the limits");
        }
        Map<String, HouseholdBudget.Limit> limits = new HashMap<>();
        for (HouseholdBudgetUpdateDTO.Limit limit : request.limits()) {
            String key = checked(limit);
            if (limits.put(key, new HouseholdBudget.Limit(HouseholdCategories.isOwn(key) ? limit.name().strip() : null,
                    limit.amount())) != null) {
                throw new IllegalArgumentException("A category can have only one limit");
            }
        }
        HouseholdBudget budget = repository.findById(partnershipId).orElseGet(() -> new HouseholdBudget(partnershipId));
        budget.change(request.period(), request.startDay(), NumbersService.mainCurrency(request.currency()), limits);
        repository.save(budget);
    }

    //The partner may have made a category the user doesn't have, so its name is enough
    private static String checked(HouseholdBudgetUpdateDTO.Limit limit) {
        boolean known = limit != null && (limit.code() != null ? limit.code().matches("[A-Z_]{1,50}")
                : limit.name() != null && !limit.name().isBlank() && limit.name().strip().length() <= 100);
        if (!known) throw new IllegalArgumentException("Choose a category for each limit");
        BigDecimal amount = limit.amount();
        if (amount == null || amount.signum() < 0 || amount.stripTrailingZeros().scale() > 2 || amount.precision() - amount.scale() > 12) {
            throw new IllegalArgumentException("A limit is an amount from 0 up");
        }
        return HouseholdCategories.keyOf(limit.code(), limit.name());
    }

    private Partnership partnershipOf(UUID userId) {
        return partnershipRepository.activeOf(userId).orElseThrow(() -> new ResourceNotFoundException(PartnerService.NO_HOUSEHOLD));
    }

    private static HouseholdLimitResponseDTO toDTO(String key, HouseholdBudget.Limit limit, List<Part> parts) {
        BigDecimal spent = BigDecimal.ZERO;
        BigDecimal usuallyLeft = BigDecimal.ZERO;
        for (Part part : parts) {
            for (BudgetSpendingDTO.Spending each : part.of(key)) {
                spent = plus(spent, each.spent());
                usuallyLeft = plus(usuallyLeft, each.usuallyLeft());
            }
        }
        return new HouseholdLimitResponseDTO(key, HouseholdCategories.isOwn(key) ? null : key, limit.name(),
                money(limit.amount()), money(spent), money(usuallyLeft));
    }

    //One unknown amount makes the sum unknown
    private static BigDecimal plus(BigDecimal sum, BigDecimal amount) {
        return sum == null || amount == null ? null : sum.add(amount);
    }

    private static String money(BigDecimal amount) {
        return ProfileNumbers.rounded(amount, 2);
    }
}
