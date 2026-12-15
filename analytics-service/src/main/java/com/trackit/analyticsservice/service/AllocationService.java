package com.trackit.analyticsservice.service;

import com.trackit.analyticsservice.dto.response.AllocationResponseDTO;
import com.trackit.analyticsservice.model.AccountSource;
import com.trackit.analyticsservice.model.AccountSummary;
import com.trackit.analyticsservice.model.Allocation;
import com.trackit.analyticsservice.model.FxRates;
import com.trackit.analyticsservice.repository.AllocationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

// What the open investment accounts hold now. Apart from rounding, the total is the investments part of net worth.
@Service
@RequiredArgsConstructor
public class AllocationService {

    private final AccountSelector accountSelector;
    private final AllocationRepository allocationRepository;
    private final RateLoader rateLoader;

    private record Item(Allocation allocation, BigDecimal value) {}

    @Transactional(readOnly = true)
    public AllocationResponseDTO getAllocation(UUID userId, String currency, Set<UUID> accountIds) {
        List<AccountSummary> accounts = accountSelector.select(userId, accountIds, AccountSource.INVESTMENT).stream()
                .filter(summary -> !summary.account().closed())
                .toList();
        Map<UUID, String> currencies = accounts.stream().collect(Collectors.toMap(
                summary -> summary.account().id(), summary -> summary.account().currency()));
        FxRates rates = rateLoader.load(currency, currencies.values().stream());
        LocalDate today = accounts.stream().map(AccountSummary::lastDate).filter(Objects::nonNull)
                .max(Comparator.naturalOrder()).orElse(null);

        List<Item> items = allocationRepository.find(currencies.keySet()).stream()
                .map(allocation -> new Item(allocation, allocation.value() == null ? null : round(
                        rates.convert(allocation.value(), currencies.get(allocation.accountId()), currency, today))))
                .sorted(Comparator.comparing(Item::value, Comparator.nullsFirst(Comparator.naturalOrder())).reversed())
                .toList();
        Total sum = new Total();
        items.forEach(item -> sum.add(item.value()));
        BigDecimal total = sum.rounded();

        AllocationResponseDTO response = new AllocationResponseDTO();
        response.setCurrency(currency);
        response.setTotal(Total.text(total));
        response.setAccounts(AccountSelector.toResponseDTOs(accounts));
        response.setItems(items.stream().map(item -> toResponseDTO(item, total)).toList());
        return response;
    }

    private static BigDecimal round(BigDecimal amount) {
        return amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP);
    }

    private static AllocationResponseDTO.ItemDTO toResponseDTO(Item item, BigDecimal total) {
        Allocation allocation = item.allocation();
        AllocationResponseDTO.ItemDTO response = new AllocationResponseDTO.ItemDTO();
        response.setAccountId(allocation.accountId().toString());
        response.setInstrumentId(Objects.toString(allocation.instrumentId(), null));
        response.setName(allocation.instrumentName());
        response.setType(allocation.instrumentType());
        response.setCountry(allocation.country());
        response.setCurrency(allocation.currency());
        response.setPriceDate(Objects.toString(allocation.priceDate(), null));
        response.setValue(Total.text(item.value()));
        response.setPercent(total == null || total.signum() == 0 ? null
                : item.value().multiply(BigDecimal.valueOf(100)).divide(total, 2, RoundingMode.HALF_UP).toPlainString());
        return response;
    }
}
