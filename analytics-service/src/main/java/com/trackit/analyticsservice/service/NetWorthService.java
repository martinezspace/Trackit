package com.trackit.analyticsservice.service;

import com.trackit.analyticsservice.dto.response.NetWorthResponseDTO;
import com.trackit.analyticsservice.exception.ResourceNotFoundException;
import com.trackit.analyticsservice.model.Account;
import com.trackit.analyticsservice.model.AccountSource;
import com.trackit.analyticsservice.model.DailyValue;
import com.trackit.analyticsservice.model.FxRates;
import com.trackit.analyticsservice.repository.AccountValueRepository;
import com.trackit.analyticsservice.repository.FxRateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Currency;
import java.util.HashSet;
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

    private final AccountValueRepository accountValueRepository;
    private final FxRateRepository fxRateRepository;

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
        requireCurrency(currency);

        List<History> histories = loadHistories(userId, accountIds);
        Set<String> currencies = new HashSet<>(Set.of(currency));
        histories.forEach(history -> currencies.add(history.account().currency()));
        FxRates rates = fxRateRepository.load(currencies);

        NetWorthResponseDTO response = new NetWorthResponseDTO();
        response.setCurrency(currency);
        response.setAccounts(histories.stream().map(NetWorthService::toAccountDTO).toList());
        response.setDays(calculateDays(histories, from, to, currency, rates));
        return response;
    }

    private static void requireCurrency(String currency) {
        try {
            Currency.getInstance(currency);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown currency, use a code such as PLN");
        }
    }

    private List<History> loadHistories(UUID userId, Set<UUID> accountIds) {
        boolean all = accountIds == null || accountIds.isEmpty();
        List<Account> accounts = accountValueRepository.findAccounts(userId).stream()
                .filter(account -> all || accountIds.contains(account.id()))
                .toList();
        if (!all && accounts.size() < accountIds.size()) {
            throw new ResourceNotFoundException("Account not found");
        }

        Map<UUID, TreeMap<LocalDate, BigDecimal>> values = accounts.stream()
                .collect(Collectors.toMap(Account::id, account -> new TreeMap<>()));
        for (DailyValue value : accountValueRepository.findValues(userId)) {
            if (values.containsKey(value.accountId())) values.get(value.accountId()).put(value.date(), value.value());
        }
        return accounts.stream().map(account -> new History(account, values.get(account.id()))).toList();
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
            day.setInvestments(text(investments));
            day.setBank(text(bank));
            day.setNetWorth(investments == null || bank == null ? null : text(investments.add(bank)));
            days.add(day);
        }
        return days;
    }

    // Null when one of the values or rates is unknown
    private static BigDecimal sum(List<History> histories, AccountSource source, LocalDate date, String currency,
                                  FxRates rates) {
        BigDecimal sum = BigDecimal.ZERO;
        for (History history : histories) {
            if (history.account().source() != source || !history.countsOn(date)) continue;
            BigDecimal value = history.values().floorEntry(date).getValue();
            BigDecimal converted = value == null ? null
                    : rates.convert(value, history.account().currency(), currency, date);
            if (converted == null) return null;
            sum = sum.add(converted);
        }
        return sum.setScale(2, RoundingMode.HALF_UP);
    }

    private static NetWorthResponseDTO.AccountDTO toAccountDTO(History history) {
        Account account = history.account();
        TreeMap<LocalDate, BigDecimal> values = history.values();
        NetWorthResponseDTO.AccountDTO response = new NetWorthResponseDTO.AccountDTO();
        response.setId(account.id().toString());
        response.setName(account.name());
        response.setSource(account.source().name());
        response.setType(account.type());
        response.setCurrency(account.currency());
        response.setClosed(account.closed());
        if (!values.isEmpty()) {
            response.setFirstDate(values.firstKey().toString());
            response.setLastDate(values.lastKey().toString());
            response.setLatestValue(text(values.lastEntry().getValue()));
        }
        return response;
    }

    private static String text(BigDecimal amount) {
        return amount == null ? null : amount.toPlainString();
    }
}
