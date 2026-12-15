package com.trackit.analyticsservice.service;

import com.trackit.analyticsservice.dto.response.CashflowResponseDTO;
import com.trackit.analyticsservice.dto.response.CategorySpendingResponseDTO;
import com.trackit.analyticsservice.model.AccountSource;
import com.trackit.analyticsservice.model.AccountSummary;
import com.trackit.analyticsservice.model.CashflowEntry;
import com.trackit.analyticsservice.model.FxRates;
import com.trackit.analyticsservice.repository.CashflowRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

// Income and spending per month, in total and by category. Each amount is converted with the rate of its own day.
@Service
@RequiredArgsConstructor
public class CashflowService {

    private final AccountSelector accountSelector;
    private final CashflowRepository cashflowRepository;
    private final RateLoader rateLoader;

    // from and to can be null: since the first transaction, and until the newest one
    @Transactional(readOnly = true)
    public CashflowResponseDTO getCashflow(UUID userId, YearMonth from, YearMonth to, String currency,
                                           Set<UUID> accountIds) {
        Data data = load(userId, from, to, currency, accountIds);
        CashflowResponseDTO response = new CashflowResponseDTO();
        response.setCurrency(currency);
        response.setAccounts(AccountSelector.toResponseDTOs(data.accounts()));
        response.setMonths(data.months(month -> toCashflowMonth(month, data)));
        return response;
    }

    @Transactional(readOnly = true)
    public CategorySpendingResponseDTO getCategorySpending(UUID userId, YearMonth from, YearMonth to, String currency,
                                                           Set<UUID> accountIds) {
        Data data = load(userId, from, to, currency, accountIds);
        CategorySpendingResponseDTO response = new CategorySpendingResponseDTO();
        response.setCurrency(currency);
        response.setAccounts(AccountSelector.toResponseDTOs(data.accounts()));
        response.setMonths(data.months(month -> toCategoryMonth(month, data)));
        return response;
    }

    private record Data(List<AccountSummary> accounts, List<CashflowEntry> entries, String currency, FxRates rates) {

        <T> List<T> months(Function<YearMonth, T> toMonth) {
            return MonthRange.covering(entries.stream().map(CashflowEntry::date)).stream().map(toMonth).toList();
        }

        List<CashflowEntry> in(YearMonth month) {
            return entries.stream().filter(entry -> YearMonth.from(entry.date()).equals(month)).toList();
        }

        BigDecimal converted(CashflowEntry entry) {
            return rates.convert(entry.amount(), entry.currency(), currency, entry.date());
        }
    }

    private Data load(UUID userId, YearMonth from, YearMonth to, String currency, Set<UUID> accountIds) {
        MonthRange range = new MonthRange(from, to);
        List<AccountSummary> accounts = accountSelector.select(userId, accountIds, AccountSource.BANK);
        List<CashflowEntry> entries = cashflowRepository.find(AccountSelector.ids(accounts)).stream()
                .filter(entry -> range.contains(entry.date()))
                .toList();
        return new Data(accounts, entries, currency,
                rateLoader.load(currency, entries.stream().map(CashflowEntry::currency)));
    }

    private static CashflowResponseDTO.MonthDTO toCashflowMonth(YearMonth month, Data data) {
        Total income = new Total();
        Total spending = new Total();
        int count = 0;
        for (CashflowEntry entry : data.in(month)) {
            (entry.income() ? income : spending).add(data.converted(entry));
            count += entry.transactionCount();
        }
        CashflowResponseDTO.MonthDTO response = new CashflowResponseDTO.MonthDTO();
        response.setMonth(month.toString());
        response.setIncome(income.text());
        response.setSpending(spending.text());
        response.setNet(income.rounded() == null || spending.rounded() == null ? null
                : Total.text(income.rounded().subtract(spending.rounded())));
        response.setTransactionCount(count);
        return response;
    }

    private static CategorySpendingResponseDTO.MonthDTO toCategoryMonth(YearMonth month, Data data) {
        Total total = new Total();
        Map<String, List<CashflowEntry>> byCategory = new HashMap<>();
        for (CashflowEntry entry : data.in(month)) {
            if (entry.income()) continue;
            total.add(data.converted(entry));
            byCategory.computeIfAbsent(Objects.toString(entry.categoryId(), null), id -> new ArrayList<>())
                    .add(entry);
        }
        CategorySpendingResponseDTO.MonthDTO response = new CategorySpendingResponseDTO.MonthDTO();
        response.setMonth(month.toString());
        response.setTotal(total.text());
        response.setCategories(byCategory.values().stream()
                .map(entries -> toCategory(entries, data))
                .sorted(Comparator.comparing((CategorySpendingResponseDTO.CategoryDTO category) ->
                        category.getAmount() == null ? null : new BigDecimal(category.getAmount()),
                        Comparator.nullsFirst(Comparator.naturalOrder())).reversed())
                .toList());
        return response;
    }

    private static CategorySpendingResponseDTO.CategoryDTO toCategory(List<CashflowEntry> entries, Data data) {
        Total amount = new Total();
        int count = 0;
        for (CashflowEntry entry : entries) {
            amount.add(data.converted(entry));
            count += entry.transactionCount();
        }
        CashflowEntry any = entries.get(0);
        CategorySpendingResponseDTO.CategoryDTO response = new CategorySpendingResponseDTO.CategoryDTO();
        response.setId(Objects.toString(any.categoryId(), null));
        response.setName(any.categoryName());
        response.setColor(any.categoryColor());
        response.setAmount(amount.text());
        response.setTransactionCount(count);
        return response;
    }
}
