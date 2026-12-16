package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.PerformanceResponseDTO;
import com.trackit.investmentservice.dto.PortfolioAccountResponseDTO;
import com.trackit.investmentservice.dto.PortfolioDayResponseDTO;
import com.trackit.investmentservice.dto.PortfolioHoldingResponseDTO;
import com.trackit.investmentservice.dto.PortfolioResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.model.ImportStatus;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.LotSale;
import com.trackit.investmentservice.repository.ImportBatchRepository;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.LotSaleRepository;
import com.trackit.investmentservice.service.AccountHistoryService.Day;
import com.trackit.investmentservice.service.AccountHistoryService.History;
import com.trackit.investmentservice.service.AccountHistoryService.Position;
import com.trackit.investmentservice.service.Performance.Flow;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;

import static com.trackit.investmentservice.service.AccountHistoryService.addUnlessUnknown;

//Several accounts together over a period, in PLN. Worked out on request from the same days as the account history.
@Service
@RequiredArgsConstructor
public class PortfolioService {

    private static final int TREND_POINTS = 60;

    private final InvestmentAccountRepository accountRepository;
    private final LotSaleRepository lotSaleRepository;
    private final ImportBatchRepository importBatchRepository;
    private final AccountHistoryService accountHistoryService;
    private final Clock clock;

    //The change is counted from the end of the first day to the end of the last one
    private record Period(LocalDate from, LocalDate to) {
        boolean covers(LocalDate date) {
            return date.isAfter(from) && !date.isAfter(to);
        }
    }

    private record AccountHistory(InvestmentAccount account, History history, List<LotSale> sales, boolean importing) {

        //Null on days before the first transaction
        Day on(LocalDate date) {
            if (history.days().isEmpty()) return null;
            long index = ChronoUnit.DAYS.between(history.days().getFirst().date(), date);
            return index < 0 ? null : history.days().get((int) index);
        }

        //Nothing had been put in before the first transaction, so that's a real zero
        BigDecimal value(LocalDate date) {
            if (importing) return null;
            Day day = on(date);
            return day == null ? BigDecimal.ZERO : day.total();
        }

        BigDecimal cash(LocalDate date) {
            if (importing) return null;
            Day day = on(date);
            return day == null ? BigDecimal.ZERO : day.cash();
        }

        BigDecimal netDeposits(LocalDate date) {
            if (importing) return null;
            Day day = on(date);
            return day == null ? BigDecimal.ZERO : day.netDeposits();
        }

        Position position(UUID instrumentId, LocalDate date) {
            Day day = on(date);
            return day == null ? null : day.positions().get(instrumentId);
        }

        //Shares sold without a known purchase were missing from every earlier value
        boolean soldUnknownShares(Period period, UUID instrumentId) {
            return sales.stream().anyMatch(sale -> sale.getLot() == null && period.covers(sale.getSoldOn())
                    && (instrumentId == null || sale.getInstrument().getId().equals(instrumentId)));
        }
    }

    //No accounts means all open ones. from and to can be null: since the first transaction, and until today.
    @Transactional(readOnly = true)
    public PortfolioResponseDTO getPortfolio(UUID userId, Collection<UUID> accountIds, LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now(clock);
        LocalDate end = to == null || to.isAfter(today) ? today : to;
        if (from != null && !from.isBefore(end)) {
            throw new IllegalArgumentException("'from' must be before 'to' and before today");
        }

        List<AccountHistory> accounts = findAccounts(userId, accountIds).stream()
                .map(this::load)
                .toList();

        LocalDate first = accounts.stream().map(account -> account.history().days()).filter(days -> !days.isEmpty())
                .map(days -> days.getFirst().date()).min(Comparator.naturalOrder()).orElse(null);
        boolean nothingYet = first == null || first.isAfter(end);
        //The day before everything started, so that the first deposit counts as put in
        LocalDate start = nothingYet ? end.minusDays(1) : first.minusDays(1);
        if (!nothingYet && from != null && from.isAfter(start)) start = from;
        Period period = new Period(start, end);

        PortfolioResponseDTO response = new PortfolioResponseDTO();
        response.setCurrency(FxRates.PLN);
        response.setFrom(nothingYet ? null : start.toString());
        response.setTo(end.toString());
        response.setPerformance(toResponseDTO(accountsPerformance(accounts, period), dividends(accounts, period)));
        response.setDays(nothingYet ? List.of() : days(accounts, period, first));
        response.setAccounts(accounts.stream().map(account -> toAccountDTO(account, period)).toList());
        return response;
    }

    //An import saves its rows one by one and works out lots at the end. In between they don't fit together.
    private AccountHistory load(InvestmentAccount account) {
        return new AccountHistory(account, accountHistoryService.calculate(account, FxRates.PLN),
                lotSaleRepository.findByAccount_Id(account.getId()),
                importBatchRepository.existsByAccount_IdAndStatusIn(
                        account.getId(), List.of(ImportStatus.PENDING, ImportStatus.PROCESSING)));
    }

    private List<InvestmentAccount> findAccounts(UUID userId, Collection<UUID> accountIds) {
        List<InvestmentAccount> open = accountRepository.findByUserIdAndClosedAtIsNull(userId).stream()
                .sorted(Comparator.comparing(InvestmentAccount::getCreatedAt)).toList();
        if (accountIds == null || accountIds.isEmpty()) return open;

        Set<UUID> missing = new HashSet<>(accountIds);
        open.forEach(account -> missing.remove(account.getId()));
        if (!missing.isEmpty()) throw new ResourceNotFoundException("Account Not Found: " + missing.iterator().next());
        return open.stream().filter(account -> accountIds.contains(account.getId())).toList();
    }

    //Accounts

    private static Performance accountsPerformance(List<AccountHistory> accounts, Period period) {
        BigDecimal value = sum(accounts, account -> account.value(period.to()));
        if (accounts.stream().anyMatch(account -> account.soldUnknownShares(period, null))) {
            return Performance.unknown(value);
        }
        return Performance.between(period.from(), period.to(),
                sum(accounts, account -> account.value(period.from())), value,
                accounts.stream().flatMap(account -> deposits(account, period)).toList(), BigDecimal.ZERO,
                date -> accounts.stream().anyMatch(account -> !isZero(account.value(date))));
    }

    private static Stream<Flow> deposits(AccountHistory account, Period period) {
        return period.from().plusDays(1).datesUntil(period.to().plusDays(1))
                .map(date -> new Flow(date, minus(account.netDeposits(date), account.netDeposits(date.minusDays(1)))))
                .filter(flow -> flow.amount() == null || flow.amount().signum() != 0);
    }

    private static List<PortfolioDayResponseDTO> days(List<AccountHistory> accounts, Period period, LocalDate first) {
        BigDecimal valueBefore = sum(accounts, account -> account.value(period.from()));
        BigDecimal depositsBefore = sum(accounts, account -> account.netDeposits(period.from()));
        LocalDate start = period.from().isBefore(first) ? first : period.from();

        return start.datesUntil(period.to().plusDays(1)).map(date -> {
            BigDecimal putIn = minus(sum(accounts, account -> account.netDeposits(date)), depositsBefore);
            PortfolioDayResponseDTO day = new PortfolioDayResponseDTO();
            day.setDate(date.toString());
            day.setValue(money(sum(accounts, account -> account.value(date))));
            day.setWithoutEarnings(money(addUnlessUnknown(valueBefore, putIn)));
            return day;
        }).toList();
    }

    private static PortfolioAccountResponseDTO toAccountDTO(AccountHistory account, Period period) {
        LocalDate firstDay = account.history().days().isEmpty()
                ? period.to() : account.history().days().getFirst().date();

        PortfolioAccountResponseDTO response = new PortfolioAccountResponseDTO();
        response.setAccountId(account.account().getId().toString());
        response.setPerformance(toResponseDTO(
                accountsPerformance(List.of(account), period), dividends(List.of(account), period)));
        response.setCash(money(account.cash(period.to())));
        response.setImporting(account.importing());
        response.setMissingOlderTransactions(!account.importing() && (!account.history().cashIsComplete() || account.soldUnknownShares(period, null)));
        response.setTrend(trend(period, firstDay, account::value));
        response.setHoldings(account.importing() ? List.of() : holdings(account, period));
        return response;
    }

    //Instruments

    //Held at the end, or traded during the period
    private static List<PortfolioHoldingResponseDTO> holdings(AccountHistory account, Period period) {
        Map<UUID, Instrument> instruments = new LinkedHashMap<>();
        Day lastDay = account.on(period.to());
        for (InvestmentTransaction transaction : account.history().transactions()) {
            Instrument instrument = transaction.getInstrument();
            if (instrument == null) continue;
            boolean held = lastDay != null && lastDay.positions().containsKey(instrument.getId());
            if (held || period.covers(transaction.getTransactionDate())) {
                instruments.putIfAbsent(instrument.getId(), instrument);
            }
        }
        return instruments.values().stream()
                .sorted(Comparator.comparing(Instrument::getName))
                .map(instrument -> toHoldingDTO(account, instrument, period))
                .toList();
    }

    private static PortfolioHoldingResponseDTO toHoldingDTO(AccountHistory account, Instrument instrument,
                                                            Period period) {
        Position position = account.position(instrument.getId(), period.to());

        PortfolioHoldingResponseDTO response = new PortfolioHoldingResponseDTO();
        response.setInstrumentId(instrument.getId().toString());
        response.setName(instrument.getName());
        response.setTicker(instrument.getTicker());
        response.setQuantity(position == null ? "0" : plain(position.quantity()));
        response.setPerformance(toResponseDTO(
                instrumentPerformance(account, instrument.getId(), period),
                income(account, instrument.getId(), period)));

        PriceTimeline prices = account.history().prices().get(instrument.getId());
        if (prices == null) {
            response.setTrend(List.of());
            return response;
        }
        prices.on(period.to()).ifPresent(price -> {
            response.setPrice(plain(price.amount()));
            response.setPriceCurrency(price.currency());
            response.setPriceDate(price.date().toString());
            response.setPriceSource(price.source().name());
        });
        response.setTrend(trend(period, period.from(), date -> prices.on(date)
                .flatMap(price -> account.history().rates()
                        .convertOn(price.amount(), price.currency(), FxRates.PLN, date))
                .orElse(null)));
        return response;
    }

    private static Performance instrumentPerformance(AccountHistory account, UUID instrumentId, Period period) {
        BigDecimal value = valueOf(account.position(instrumentId, period.to()));
        if (account.soldUnknownShares(period, instrumentId)) return Performance.unknown(value);

        List<Flow> trades = transactions(account, instrumentId, period)
                .filter(InvestmentTransaction::isTrade)
                .map(trade -> new Flow(trade.getTransactionDate(), signed(trade, account.history().rates())))
                .toList();
        return Performance.between(period.from(), period.to(),
                valueOf(account.position(instrumentId, period.from())), value, trades,
                income(account, instrumentId, period), date -> account.position(instrumentId, date) != null);
    }

    //Nothing held is worth 0, while something held without a price is unknown
    private static BigDecimal valueOf(Position position) {
        return position == null ? BigDecimal.ZERO : position.value();
    }

    //Income

    private static BigDecimal dividends(List<AccountHistory> accounts, Period period) {
        return sum(accounts, account -> account.importing() ? null : income(account, null, period));
    }

    //What instruments paid out, after tax. Brokers write the tax in the same row or in one of its own.
    private static BigDecimal income(AccountHistory account, UUID instrumentId, Period period) {
        return sum(transactions(account, instrumentId, period)
                        .filter(transaction -> transaction.getInstrument() != null && !transaction.isTrade()).toList(),
                transaction -> signed(transaction, account.history().rates()));
    }

    private static Stream<InvestmentTransaction> transactions(AccountHistory account, UUID instrumentId,
                                                              Period period) {
        return account.history().transactions().stream()
                .filter(transaction -> period.covers(transaction.getTransactionDate()))
                .filter(transaction -> instrumentId == null || transaction.getInstrument() != null
                        && transaction.getInstrument().getId().equals(instrumentId));
    }

    //In PLN. For a trade the money put into the instrument, for anything else the money it brought in.
    private static BigDecimal signed(InvestmentTransaction transaction, FxRates rates) {
        boolean negative = switch (transaction.getTransactionType()) {
            case SELL, FEE, TAX, WITHDRAWAL -> true;
            case BUY, DIVIDEND, INTEREST, DEPOSIT -> false;
        };
        return rates.convertTrade(transaction.getAmount(), transaction.getCurrency(), FxRates.PLN,
                        transaction.getTransactionDate())
                .map(amount -> negative ? amount.negate() : amount)
                .orElse(null);
    }

    //Helpers

    private static List<String> trend(Period period, LocalDate notBefore, Function<LocalDate, BigDecimal> value) {
        LocalDate start = notBefore.isAfter(period.from()) ? notBefore : period.from();
        long days = ChronoUnit.DAYS.between(start, period.to());
        if (days <= 0) return List.of();

        long points = Math.min(days, TREND_POINTS);
        List<String> trend = new ArrayList<>();
        for (long point = 0; point <= points; point++) {
            BigDecimal amount = value.apply(start.plusDays(days * point / points));
            if (amount != null) trend.add(money(amount));
        }
        return trend;
    }

    private static PerformanceResponseDTO toResponseDTO(Performance performance, BigDecimal dividends) {
        PerformanceResponseDTO response = new PerformanceResponseDTO();
        response.setValue(money(performance.value()));
        response.setChange(money(performance.change()));
        response.setChangePct(Objects.toString(performance.changePct(), null));
        response.setPutIn(money(performance.putIn()));
        response.setEarned(money(performance.earned()));
        response.setReturnPct(Objects.toString(performance.returnPct(), null));
        response.setDividends(money(dividends));
        return response;
    }

    //One unknown amount makes the whole sum unknown
    private static <T> BigDecimal sum(List<T> items, Function<T, BigDecimal> amount) {
        BigDecimal sum = BigDecimal.ZERO;
        for (T item : items) sum = addUnlessUnknown(sum, amount.apply(item));
        return sum;
    }

    private static BigDecimal minus(BigDecimal a, BigDecimal b) {
        return a == null || b == null ? null : a.subtract(b);
    }

    private static boolean isZero(BigDecimal amount) {
        return amount != null && amount.signum() == 0;
    }

    private static String money(BigDecimal amount) {
        return amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private static String plain(BigDecimal amount) {
        return amount.signum() == 0 ? "0" : amount.stripTrailingZeros().toPlainString();
    }
}
