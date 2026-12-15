package com.trackit.analyticsservice.service;

import com.trackit.analyticsservice.dto.response.NetWorthResponseDTO;
import com.trackit.analyticsservice.model.Account;
import com.trackit.analyticsservice.model.AccountSource;
import com.trackit.analyticsservice.model.AccountSummary;
import com.trackit.analyticsservice.model.DailyValue;
import com.trackit.analyticsservice.model.FxRates;
import com.trackit.analyticsservice.repository.DailyValueRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

// Adds up the daily values of the chosen accounts, each converted with the rate of that day
@Service
@RequiredArgsConstructor
public class NetWorthService {

    private final AccountSelector accountSelector;
    private final DailyValueRepository dailyValueRepository;
    private final RateLoader rateLoader;

    private record History(Account account, TreeMap<LocalDate, BigDecimal> values) {

        // Before the first value the account isn't counted. Afterwards the last known value stays,
        // so a bank that is synced once a week doesn't make the total jump, until the account is closed.
        boolean countsOn(LocalDate date) {
            return !values.isEmpty() && !date.isBefore(values.firstKey())
                    && !(account.closed() && date.isAfter(values.lastKey()));
        }
    }

    // from and to can be null: since the first value, and until the newest one. No accountIds means all of them.
    @Transactional(readOnly = true)
    public NetWorthResponseDTO getNetWorth(UUID userId, LocalDate from, LocalDate to, String currency,
                                           Set<UUID> accountIds) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("'from' must not be after 'to'");
        }
        List<AccountSummary> accounts = accountSelector.select(userId, accountIds);
        FxRates rates = rateLoader.load(currency, accounts.stream().map(summary -> summary.account().currency()));

        NetWorthResponseDTO response = new NetWorthResponseDTO();
        response.setCurrency(currency);
        response.setAccounts(AccountSelector.toResponseDTOs(accounts));
        response.setDays(calculateDays(loadHistories(accounts), from, to, currency, rates));
        return response;
    }

    private List<History> loadHistories(List<AccountSummary> accounts) {
        Map<UUID, TreeMap<LocalDate, BigDecimal>> values = accounts.stream()
                .collect(Collectors.toMap(summary -> summary.account().id(), summary -> new TreeMap<>()));
        for (DailyValue value : dailyValueRepository.find(values.keySet())) {
            values.get(value.accountId()).put(value.date(), value.value());
        }
        return accounts.stream()
                .map(summary -> new History(summary.account(), values.get(summary.account().id())))
                .toList();
    }

    private List<NetWorthResponseDTO.DayDTO> calculateDays(
            List<History> histories, LocalDate from, LocalDate to, String currency, FxRates rates) {
        List<History> started = histories.stream().filter(history -> !history.values().isEmpty()).toList();
        if (started.isEmpty()) return List.of();
        LocalDate first = started.stream().map(history -> history.values().firstKey())
                .min(Comparator.naturalOrder()).orElseThrow();
        LocalDate last = started.stream().map(history -> history.values().lastKey())
                .max(Comparator.naturalOrder()).orElseThrow();
        if (from != null && from.isAfter(first)) first = from;
        if (to != null && to.isBefore(last)) last = to;

        List<NetWorthResponseDTO.DayDTO> days = new ArrayList<>();
        for (LocalDate date = first; !date.isAfter(last); date = date.plusDays(1)) {
            BigDecimal investments = sum(started, AccountSource.INVESTMENT, date, currency, rates);
            BigDecimal bank = sum(started, AccountSource.BANK, date, currency, rates);

            NetWorthResponseDTO.DayDTO day = new NetWorthResponseDTO.DayDTO();
            day.setDate(date.toString());
            day.setInvestments(Total.text(investments));
            day.setBank(Total.text(bank));
            day.setNetWorth(investments == null || bank == null ? null : Total.text(investments.add(bank)));
            days.add(day);
        }
        return days;
    }

    // Null when one of the values or rates is unknown
    private static BigDecimal sum(List<History> histories, AccountSource source, LocalDate date, String currency,
                                  FxRates rates) {
        Total total = new Total();
        for (History history : histories) {
            if (history.account().source() != source || !history.countsOn(date)) continue;
            BigDecimal value = history.values().floorEntry(date).getValue();
            total.add(value == null ? null : rates.convert(value, history.account().currency(), currency, date));
        }
        return total.rounded();
    }
}
