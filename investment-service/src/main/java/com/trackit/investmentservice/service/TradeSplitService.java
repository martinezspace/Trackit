package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.SplitShareResponseDTO;
import com.trackit.investmentservice.dto.TradeResponseDTO;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.investmentservice.fx.MainCurrency;
import com.trackit.investmentservice.repository.InstrumentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.trackit.investmentservice.service.Amounts.plain;

/**
 * Recent buys and sales with what they did to their account, in percent only, so that the user can write about them.
 * Each account on its own, because the user shares accounts one by one and a post says which it's about.
 */
@Service
@RequiredArgsConstructor
public class TradeSplitService {

    private final AccountHistoryLoader accountHistoryLoader;
    private final InstrumentRepository instrumentRepository;
    private final Clock clock;

    private record Entry(AccountHistory account, InvestmentTransaction transaction) {}

    //Brokers split one order into parts, such as XTB's whole and fractional shares, so a day's buys or sales of one
    //instrument in one account are one trade
    private record Trade(LocalDate date, AccountHistory account, UUID instrumentId, TransactionType type) {

        //The same for the same trade, however many parts it has and whenever they're imported
        UUID id() {
            String key = date + "|" + account.account().getId() + "|" + instrumentId + "|" + type;
            return UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
        }
    }

    private record AccountDay(AccountHistory account, LocalDate date) {}

    //What one day of an account looked like: each instrument's value, the cash and the total. Null when unknown.
    private record Split(Map<UUID, BigDecimal> values, BigDecimal cash, BigDecimal total) {}

    //Shares moved in from another broker aren't a decision, so only buys and sales count. The newest first.
    @Transactional(readOnly = true)
    public List<TradeResponseDTO> recentTrades(UUID userId, LocalDate since) {
        LocalDate today = LocalDate.now(clock);
        List<AccountHistory> accounts = accountHistoryLoader.load(userId, List.of(), MainCurrency.of(null));
        List<Entry> trades = accounts.stream()
                .flatMap(account -> account.transactions(null, date -> !date.isBefore(since) && !date.isAfter(today))
                        .filter(transaction -> transaction.getInstrument() != null)
                        .filter(transaction -> transaction.getTransactionType() == TransactionType.BUY
                                || transaction.getTransactionType() == TransactionType.SELL)
                        .map(transaction -> new Entry(account, transaction)))
                .sorted(Comparator.comparing(Entry::transaction, AccountHistory.NEWEST_FIRST)
                        .thenComparing(entry -> entry.transaction().getId()))
                .toList();
        if (trades.isEmpty()) return List.of();

        Map<AccountDay, Split> splits = new HashMap<>();
        Function<AccountDay, Split> splitOn = day -> splits.computeIfAbsent(day, key -> split(key.account(), key.date()));
        Map<UUID, Instrument> instruments = instrumentRepository.findAllById(trades.stream()
                        .flatMap(entry -> heldIds(entry.account(), entry))
                        .collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(Instrument::getId, Function.identity()));

        Map<Trade, List<InvestmentTransaction>> parts = new LinkedHashMap<>();
        trades.forEach(entry -> {
            InvestmentTransaction part = entry.transaction();
            Trade trade = new Trade(part.getTransactionDate(), entry.account(), part.getInstrument().getId(),
                    part.getTransactionType());
            parts.computeIfAbsent(trade, key -> new ArrayList<>()).add(part);
        });

        return parts.entrySet().stream().map(entry -> {
            Trade trade = entry.getKey();
            Instrument instrument = entry.getValue().getFirst().getInstrument();
            Split before = splitOn.apply(new AccountDay(trade.account(), trade.date().minusDays(1)));
            Split after = splitOn.apply(new AccountDay(trade.account(), trade.date()));
            return new TradeResponseDTO(trade.id().toString(), trade.date().toString(), trade.type().name(),
                    trade.account().account().getId().toString(),
                    instrument.getId().toString(), instrument.getName(), instrument.getTicker(),
                    quantityOf(entry.getValue()),
                    percentOf(before, instrument.getId()), percentOf(after, instrument.getId()),
                    shares(before, instruments), shares(after, instruments),
                    percent(before.cash(), before.total()), percent(after.cash(), after.total()));
        }).toList();
    }

    //Unknown when any part's is
    private static String quantityOf(List<InvestmentTransaction> parts) {
        if (parts.stream().anyMatch(part -> part.getQuantity() == null)) return null;
        return plain(parts.stream().map(InvestmentTransaction::getQuantity).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private static java.util.stream.Stream<UUID> heldIds(AccountHistory account, Entry entry) {
        LocalDate date = entry.transaction().getTransactionDate();
        return java.util.stream.Stream.of(date.minusDays(1), date)
                .map(account::on).filter(java.util.Objects::nonNull)
                .flatMap(day -> day.positions().keySet().stream());
    }

    private static Split split(AccountHistory account, LocalDate date) {
        BigDecimal total = account.value(date);
        BigDecimal cash = account.cash(date);
        Map<UUID, BigDecimal> values = new HashMap<>();
        AccountHistoryService.Day day = account.on(date);
        if (day != null) {
            for (Map.Entry<UUID, AccountHistoryService.Position> held : day.positions().entrySet()) {
                BigDecimal value = held.getValue().value();
                if (value == null) return new Split(Map.of(), null, null);
                values.merge(held.getKey(), value, BigDecimal::add);
            }
        }
        return new Split(values, cash, total);
    }

    private static String percentOf(Split split, UUID instrumentId) {
        return percent(split.values().getOrDefault(instrumentId, BigDecimal.ZERO), split.total());
    }

    private static List<SplitShareResponseDTO> shares(Split split, Map<UUID, Instrument> instruments) {
        if (split.total() == null) return List.of();
        return split.values().entrySet().stream()
                .sorted(Map.Entry.<UUID, BigDecimal>comparingByValue().reversed())
                .map(held -> {
                    Instrument instrument = instruments.get(held.getKey());
                    return new SplitShareResponseDTO(held.getKey().toString(),
                            instrument == null ? "" : instrument.getName(),
                            instrument == null ? null : instrument.getTicker(), percent(held.getValue(), split.total()));
                })
                .filter(share -> share.percent() != null)
                .toList();
    }

    //One decimal is enough to see the change, and less of a hint at the amount
    private static String percent(BigDecimal part, BigDecimal whole) {
        BigDecimal percent = Amounts.percent(part, whole);
        return percent == null ? null : percent.setScale(1, RoundingMode.HALF_UP).toPlainString();
    }
}
