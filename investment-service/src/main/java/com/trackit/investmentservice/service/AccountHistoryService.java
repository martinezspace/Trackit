package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.DailyValueResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.fx.FxRateService;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.model.InstrumentPrice;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.Lot;
import com.trackit.investmentservice.model.LotSale;
import com.trackit.investmentservice.model.PriceHistory;
import com.trackit.investmentservice.model.StockSplit;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.repository.LotRepository;
import com.trackit.investmentservice.repository.LotSaleRepository;
import com.trackit.investmentservice.repository.PriceHistoryRepository;
import com.trackit.investmentservice.repository.StockSplitRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

//What an account was worth on every day since its first transaction
//Worked out on request like holdings, so imports, splits and late prices never leave old values behind
@Service
@RequiredArgsConstructor
public class AccountHistoryService {

    //Rounding by the broker can take the calculated cash slightly below zero
    private static final BigDecimal LOWEST_CASH = new BigDecimal("-1");

    //An order placed before the market opens can go through at a higher price than there was money for. The account is
    //then below zero until the next deposit, by a small part of what was bought that day.
    private static final BigDecimal OVERSPENT = new BigDecimal("0.1");

    //Less than this is left over from rounding after a split
    static final BigDecimal NOTHING_HELD = new BigDecimal("0.00000001");

    private static final BigDecimal NO_MONEY = new BigDecimal("0.005");

    //Moving shares to another broker usually takes days, sometimes weeks
    private static final int LONGEST_MOVE = 60;

    private final InvestmentAccountRepository accountRepository;
    private final InvestmentTransactionRepository transactionRepository;
    private final LotRepository lotRepository;
    private final LotSaleRepository lotSaleRepository;
    private final PriceHistoryRepository priceHistoryRepository;
    private final StockSplitRepository stockSplitRepository;
    private final FxRateService fxRateService;
    private final Clock clock;

    //from and to can be null: since the first transaction, and until today or the day the account was closed
    @Transactional(readOnly = true)
    public List<DailyValueResponseDTO> getDailyValues(UUID accountId, UUID userId, LocalDate from, LocalDate to) {
        InvestmentAccount account = accountRepository.findByIdAndUserId(accountId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account Not Found: " + accountId));
        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("'from' must not be after 'to'");
        }

        return calculate(account, account.getCurrency()).days().stream()
                .filter(day -> from == null || !day.date().isBefore(from))
                .filter(day -> to == null || !day.date().isAfter(to))
                .map(day -> toResponseDTO(day, account.getCurrency()))
                .toList();
    }

    //Amounts are null when unknown. positions has only what was held that day.
    //zloty is the part of cash that is in PLN itself, in PLN whatever the currency of the rest
    record Day(LocalDate date, BigDecimal securities, BigDecimal cash, BigDecimal zloty, BigDecimal netDeposits,
               LocalDate oldestPriceDate, Map<UUID, Position> positions) {

        BigDecimal total() {
            return addUnlessUnknown(securities, cash);
        }
    }

    record Position(BigDecimal quantity, BigDecimal value) {}

    //Every day since the first transaction, with what it was worked out from. No days when there are no transactions.
    record History(List<Day> days, boolean cashIsComplete, List<InvestmentTransaction> transactions,
                   Map<UUID, PriceTimeline> prices, FxRates rates, Map<UUID, LocalDate> arrivals) {

        //Shares moved to another of the user's accounts count here until they arrive there. Otherwise they would be
        //nowhere for the days in between, and look like new money when they arrive.
        LocalDate countsOn(InvestmentTransaction transaction) {
            return arrivals.getOrDefault(transaction.getId(), transaction.getTransactionDate());
        }
    }

    private record Securities(BigDecimal value, LocalDate oldestPriceDate, Map<UUID, Position> positions) {}

    //Part of the caller's database transaction
    History calculate(InvestmentAccount account, String currency) {
        List<InvestmentTransaction> transactions =
                transactionRepository.findByAccount_IdAndCancelledAtIsNull(account.getId());
        LocalDate first = transactions.stream().map(InvestmentTransaction::getTransactionDate)
                .min(Comparator.naturalOrder()).orElse(null);
        if (first == null) {
            return new History(List.of(), true, List.of(), Map.of(), loadRates(currency, List.of(), Map.of()), Map.of());
        }

        Map<UUID, List<StockSplit>> splits = new HashMap<>();
        Map<UUID, PriceTimeline> prices = loadPrices(transactions, splits);
        Map<UUID, LocalDate> arrivals = loadArrivals(account, transactions);
        Map<LocalDate, Map<UUID, BigDecimal>> quantityChanges = loadQuantityChanges(account, splits, arrivals);
        Map<LocalDate, List<InvestmentTransaction>> byDate = transactions.stream().collect(Collectors.groupingBy(
                transaction -> arrivals.getOrDefault(transaction.getId(), transaction.getTransactionDate())));
        FxRates rates = loadRates(currency, transactions, prices);

        List<Day> days = new ArrayList<>();
        Map<UUID, BigDecimal> held = new HashMap<>();
        Map<String, BigDecimal> cash = new HashMap<>();
        BigDecimal netDeposits = BigDecimal.ZERO;
        boolean cashIsComplete = true;
        boolean belowZero = false;
        BigDecimal lowestCash = LOWEST_CASH;

        LocalDate last = lastDay(account);
        for (LocalDate date = first; !date.isAfter(last); date = date.plusDays(1)) {
            quantityChanges.getOrDefault(date, Map.of())
                    .forEach((instrument, change) -> held.merge(instrument, change, BigDecimal::add));
            for (InvestmentTransaction transaction : byDate.getOrDefault(date, List.of())) {
                cash.merge(transaction.getCurrency(), cashChange(transaction), BigDecimal::add);
                netDeposits = addUnlessUnknown(netDeposits, depositIn(currency, transaction, date, prices, rates));
            }

            BigDecimal cashValue = cashValue(cash, currency, date, rates);
            if (cashValue != null) {
                boolean wasBelowZero = belowZero;
                belowZero = cashValue.compareTo(LOWEST_CASH) < 0;
                if (belowZero && !wasBelowZero) {
                    lowestCash = lowestAfter(byDate.getOrDefault(date, List.of()), currency, date, rates);
                }
                if (belowZero && cashValue.compareTo(lowestCash) < 0) cashIsComplete = false;
            }
            Securities securities = securitiesValue(held, prices, currency, date, rates);
            days.add(new Day(date, securities.value(), cashValue, cash.getOrDefault(FxRates.PLN, BigDecimal.ZERO),
                    netDeposits, securities.oldestPriceDate(), securities.positions()));
        }

        //A broker account can't go further below zero, so older transactions are missing.
        //The balance is then wrong on every day, not only on the days it shows.
        if (!cashIsComplete) {
            days.replaceAll(day -> new Day(
                    day.date(), day.securities(), null, null, null, day.oldestPriceDate(), day.positions()));
        }
        return new History(days, cashIsComplete, transactions, prices, rates, arrivals);
    }

    //The last day anything happened on an account that has nothing left, neither shares nor cash.
    //Empty while something is left, or when that isn't known.
    @Transactional(readOnly = true)
    public Optional<LocalDate> emptySince(InvestmentAccount account) {
        History history = calculate(account, account.getCurrency());
        if (history.days().isEmpty() || !history.cashIsComplete()) return Optional.empty();
        Day last = history.days().getLast();
        if (!last.positions().isEmpty() || last.total() == null || last.total().abs().compareTo(NO_MONEY) >= 0) {
            return Optional.empty();
        }
        return history.transactions().stream().map(history::countsOn).max(Comparator.naturalOrder());
    }

    //Today, or the day the account was closed
    private LocalDate lastDay(InvestmentAccount account) {
        return account.getClosedAt() == null
                ? LocalDate.now(clock)
                : LocalDate.ofInstant(account.getClosedAt(), clock.getZone());
    }

    //Loading

    private Map<UUID, PriceTimeline> loadPrices(
            List<InvestmentTransaction> transactions, Map<UUID, List<StockSplit>> splits) {
        Map<UUID, List<InvestmentTransaction>> trades = transactions.stream()
                .filter(InvestmentTransaction::isTrade)
                .collect(Collectors.groupingBy(trade -> trade.getInstrument().getId()));
        if (trades.isEmpty()) return Map.of();

        stockSplitRepository.findByInstrument_IdInOrderBySplitDateAsc(trades.keySet()).forEach(split ->
                splits.computeIfAbsent(split.getInstrument().getId(), id -> new ArrayList<>()).add(split));
        Map<UUID, List<PriceHistory>> marketPrices = priceHistoryRepository.findAllForInstruments(trades.keySet())
                .stream()
                .collect(Collectors.groupingBy(price -> price.getListing().getInstrument().getId()));

        Map<UUID, PriceTimeline> prices = new HashMap<>();
        trades.forEach((instrument, instrumentTrades) -> prices.put(instrument, new PriceTimeline(
                marketPrices.getOrDefault(instrument, List.of()), instrumentTrades,
                splits.getOrDefault(instrument, List.of()))));
        return prices;
    }

    //When moved shares arrived at another of the user's accounts: as many of the same instrument, on the same day or
    //soon after. By day, because a broker can split them into parts. Without an entry when they can't be found there.
    private Map<UUID, LocalDate> loadArrivals(InvestmentAccount account, List<InvestmentTransaction> transactions) {
        List<InvestmentTransaction> movedOut = transactions.stream().filter(InvestmentTransaction::isMovedOut).toList();
        if (movedOut.isEmpty()) return Map.of();
        Map<UUID, TreeMap<LocalDate, BigDecimal>> arrived = quantitiesByDay(transactionRepository
                .findByAccount_UserIdAndTransactionTypeAndCancelledAtIsNull(account.getUserId(), TransactionType.TRANSFER_IN)
                .stream().filter(arrival -> !arrival.getAccount().getId().equals(account.getId())).toList());
        Map<UUID, TreeMap<LocalDate, BigDecimal>> left = quantitiesByDay(movedOut);

        Map<UUID, LocalDate> arrivals = new HashMap<>();
        for (InvestmentTransaction transaction : movedOut) {
            UUID instrument = transaction.getInstrument().getId();
            LocalDate date = transaction.getTransactionDate();
            BigDecimal quantity = left.get(instrument).get(date);
            arrived.getOrDefault(instrument, new TreeMap<>())
                    .subMap(date, true, date.plusDays(LONGEST_MOVE), true).entrySet().stream()
                    .filter(day -> day.getValue().subtract(quantity).abs().compareTo(NOTHING_HELD) < 0)
                    .findFirst().ifPresent(day -> arrivals.put(transaction.getId(), day.getKey()));
        }
        return arrivals;
    }

    private static Map<UUID, TreeMap<LocalDate, BigDecimal>> quantitiesByDay(List<InvestmentTransaction> moves) {
        Map<UUID, TreeMap<LocalDate, BigDecimal>> quantities = new HashMap<>();
        moves.forEach(move -> quantities.computeIfAbsent(move.getInstrument().getId(), id -> new TreeMap<>())
                .merge(move.getTransactionDate(), move.getQuantity(), BigDecimal::add));
        return quantities;
    }

    //From lots, so the result always agrees with holdings. Everything is in today's shares.
    private Map<LocalDate, Map<UUID, BigDecimal>> loadQuantityChanges(
            InvestmentAccount account, Map<UUID, List<StockSplit>> splits, Map<UUID, LocalDate> arrivals) {
        Map<LocalDate, Map<UUID, BigDecimal>> changes = new HashMap<>();
        for (Lot lot : lotRepository.findByAccount_IdOrderByOpenedOnAsc(account.getId())) {
            addChange(changes, lot.getOpenedOn(), lot.getInstrument().getId(), lot.getQuantity());
        }
        for (LotSale sale : lotSaleRepository.findByAccount_Id(account.getId())) {
            if (sale.getLot() == null) continue;
            UUID instrument = sale.getInstrument().getId();
            BigDecimal quantity = new SplitHistory(splits.getOrDefault(instrument, List.of()))
                    .quantityToday(sale.getQuantity(), sale.getSoldOn());
            LocalDate leftOn = arrivals.getOrDefault(sale.getSaleTransaction().getId(), sale.getSoldOn());
            addChange(changes, leftOn, instrument, quantity.negate());
        }
        return changes;
    }

    private static void addChange(Map<LocalDate, Map<UUID, BigDecimal>> changes, LocalDate date, UUID instrument,
                                  BigDecimal quantity) {
        changes.computeIfAbsent(date, day -> new HashMap<>()).merge(instrument, quantity, BigDecimal::add);
    }

    private FxRates loadRates(String currency, List<InvestmentTransaction> transactions,
                              Map<UUID, PriceTimeline> prices) {
        Set<String> currencies = new HashSet<>();
        currencies.add(currency);
        transactions.forEach(transaction -> {
            currencies.add(transaction.getCurrency());
            if (transaction.getTaxCurrency() != null) currencies.add(transaction.getTaxCurrency());
        });
        prices.values().forEach(timeline -> currencies.addAll(timeline.currencies()));
        currencies.remove(FxRates.PLN);
        return fxRateService.load(currencies);
    }

    //One day

    private Securities securitiesValue(Map<UUID, BigDecimal> held, Map<UUID, PriceTimeline> prices, String currency,
                                       LocalDate date, FxRates rates) {
        BigDecimal total = BigDecimal.ZERO;
        LocalDate oldest = null;
        Map<UUID, Position> positions = new HashMap<>();
        for (Map.Entry<UUID, BigDecimal> holding : held.entrySet()) {
            BigDecimal quantity = holding.getValue();
            if (quantity.abs().compareTo(NOTHING_HELD) < 0) continue;

            InstrumentPrice price = prices.get(holding.getKey()).on(date).orElse(null);
            BigDecimal value = price == null ? null : rates.convertOn(
                    quantity.multiply(price.amount()), price.currency(), currency, date).orElse(null);
            positions.put(holding.getKey(), new Position(quantity, value));
            total = addUnlessUnknown(total, value);
            if (price != null && (oldest == null || price.date().isBefore(oldest))) oldest = price.date();
        }
        return new Securities(total, oldest, positions);
    }

    private BigDecimal cashValue(Map<String, BigDecimal> cash, String currency, LocalDate date, FxRates rates) {
        BigDecimal value = BigDecimal.ZERO;
        for (Map.Entry<String, BigDecimal> balance : cash.entrySet()) {
            if (balance.getValue().signum() == 0) continue;
            value = addUnlessUnknown(value,
                    rates.convertOn(balance.getValue(), balance.getKey(), currency, date).orElse(null));
        }
        return value;
    }

    //How far below zero one day's purchases can take the cash
    private BigDecimal lowestAfter(List<InvestmentTransaction> ofTheDay, String currency, LocalDate date, FxRates rates) {
        Map<String, BigDecimal> spent = new HashMap<>();
        ofTheDay.stream().filter(transaction -> transaction.isPurchase() && !transaction.isPaidDirectly())
                .forEach(purchase -> spent.merge(purchase.getCurrency(), purchase.getAmount(), BigDecimal::add));
        BigDecimal value = cashValue(spent, currency, date, rates);
        return value == null ? LOWEST_CASH : LOWEST_CASH.min(value.multiply(OVERSPENT).negate());
    }

    private BigDecimal cashChange(InvestmentTransaction transaction) {
        if (transaction.isPaidDirectly()) return BigDecimal.ZERO;
        BigDecimal amount = transaction.getAmount();
        return switch (transaction.getTransactionType()) {
            case DEPOSIT, SELL, DIVIDEND, INTEREST, CONVERSION_IN -> amount;
            case WITHDRAWAL, BUY, FEE, TAX, CONVERSION_OUT -> amount.negate();
            case TRANSFER_IN, TRANSFER_OUT -> BigDecimal.ZERO;
        };
    }

    //Zero for anything that isn't money paid in or taken out, null when the rate is missing
    private BigDecimal depositIn(String currency, InvestmentTransaction transaction, LocalDate date,
                                 Map<UUID, PriceTimeline> prices, FxRates rates) {
        if (!transaction.isDeposit() && !transaction.isWithdrawal()) return BigDecimal.ZERO;
        if (transaction.isMoved()) {
            BigDecimal worth = worthWhenMoved(transaction, date, prices, currency, rates);
            if (worth != null) return transaction.isMovedOut() ? worth.negate() : worth;
        }

        return rates.convertTrade(transaction.getAmount(), transaction.getCurrency(), currency,
                        transaction.getTransactionDate())
                .map(amount -> transaction.isDeposit() ? amount : amount.negate())
                .orElse(null);
    }

    //Shares from another broker count at what they were worth on the day they arrived, so what they gained before
    //isn't earned in any period here: when that happened isn't known. What was paid for them stays in their lots.
    //Shares that leave count at what they are worth then too, so the two accounts together neither gain nor lose.
    //Null without a price.
    static BigDecimal worthWhenMoved(InvestmentTransaction transaction, LocalDate date, Map<UUID, PriceTimeline> prices,
                                     String currency, FxRates rates) {
        PriceTimeline timeline = prices.get(transaction.getInstrument().getId());
        if (timeline == null) return null;
        return timeline.worth(transaction.getQuantity(), date)
                .flatMap(worth -> rates.convertOn(worth.amount(), worth.currency(), currency, date))
                .orElse(null);
    }

    static BigDecimal addUnlessUnknown(BigDecimal a, BigDecimal b) {
        return a == null || b == null ? null : a.add(b);
    }

    private static DailyValueResponseDTO toResponseDTO(Day day, String currency) {
        DailyValueResponseDTO response = new DailyValueResponseDTO();
        response.setDate(day.date().toString());
        response.setCurrency(currency);
        response.setSecurities(money(day.securities()));
        response.setCash(money(day.cash()));
        response.setTotal(money(day.total()));
        response.setNetDeposits(money(day.netDeposits()));
        response.setOldestPriceDate(Objects.toString(day.oldestPriceDate(), null));
        return response;
    }

    private static String money(BigDecimal amount) {
        return amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
