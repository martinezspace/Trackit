package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.PortfolioAccountResponseDTO;
import com.trackit.investmentservice.dto.PortfolioDayResponseDTO;
import com.trackit.investmentservice.dto.PortfolioHoldingResponseDTO;
import com.trackit.investmentservice.dto.PortfolioKindResponseDTO;
import com.trackit.investmentservice.dto.PortfolioResponseDTO;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentDetails;
import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.Lot;
import com.trackit.investmentservice.model.UserInstrument;
import com.trackit.investmentservice.repository.LotRepository;
import com.trackit.investmentservice.repository.UserInstrumentRepository;
import com.trackit.investmentservice.service.AccountHistoryService.Day;
import com.trackit.investmentservice.service.AccountHistoryService.Position;
import com.trackit.investmentservice.service.Performance.Flow;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static com.trackit.investmentservice.service.AccountHistoryService.addUnlessUnknown;
import static com.trackit.investmentservice.service.Amounts.minus;
import static com.trackit.investmentservice.service.Amounts.money;
import static com.trackit.investmentservice.service.Amounts.percent;
import static com.trackit.investmentservice.service.Amounts.plain;
import static com.trackit.investmentservice.service.Amounts.plainOrNull;
import static com.trackit.investmentservice.service.Amounts.sum;

//Several accounts together over a period, in the main currency. Worked out on request from the same days as the account history.
@Service
@RequiredArgsConstructor
public class PortfolioService {

    private static final int TREND_POINTS = 60;

    private final AccountHistoryLoader accountHistoryLoader;
    private final LotRepository lotRepository;
    private final UserInstrumentRepository userInstrumentRepository;
    private final OkiTaxService okiTaxService;
    private final Clock clock;

    //No accounts means all of them, closed ones too. from and to can be null: since the first transaction, and until today.
    //With a kind, only what is of that kind and held at the end counts, as in the list of kinds, and cash doesn't.
    @Transactional(readOnly = true)
    public PortfolioResponseDTO getPortfolio(UUID userId, Collection<UUID> accountIds, LocalDate from, LocalDate to,
                                             InstrumentType kind, String currency) {
        LocalDate end = Period.end(from, to, LocalDate.now(clock));
        List<AccountHistory> accounts = accountHistoryLoader.load(userId, accountIds, currency);

        LocalDate first = accounts.stream().map(account -> account.history().days()).filter(days -> !days.isEmpty())
                .map(days -> days.getFirst().date()).min(Comparator.naturalOrder()).orElse(null);
        boolean nothingYet = first == null || first.isAfter(end);
        //The day before everything started, so that the first deposit counts as put in
        LocalDate start = nothingYet ? end.minusDays(1) : first.minusDays(1);
        if (!nothingYet && from != null && from.isAfter(start)) start = from;
        Period period = new Period(start, end);

        PortfolioResponseDTO response = new PortfolioResponseDTO();
        response.setCurrency(currency);
        response.setFrom(nothingYet ? null : start.toString());
        response.setTo(end.toString());
        response.setTaxToPay(money(taxToPay(accounts, end.getYear())));
        response.setOki(okiTaxService.estimate(userId, accounts, end.getYear()));
        Map<InstrumentType, Set<UUID>> held = heldByKind(userId, accounts, period);
        response.setKinds(kinds(held, accounts, period));
        if (kind == null) {
            response.setPerformance(accountsPerformance(accounts, period).toDTO());
            response.setDays(nothingYet ? List.of() : days(accounts, period, first));
            response.setAccounts(accounts.stream().filter(account -> account.countsIn(period))
                    .map(account -> toAccountDTO(account, period, lotsOf(account), null)).toList());
            response.setCash(money(sum(accounts, account -> account.cash(period.to()))));
        } else {
            Set<UUID> ids = held.getOrDefault(kind, Set.of());
            response.setPerformance(InstrumentPerformance.of(accounts, ids, period).toDTO());
            response.setDays(nothingYet ? List.of() : kindDays(accounts, ids, period, first));
            response.setAccounts(accounts.stream()
                    .filter(account -> holdsAny(account, ids, period.to()))
                    .map(account -> toAccountDTO(account, period, lotsOf(account), ids))
                    .toList());
            response.setCash(money(BigDecimal.ZERO));
        }
        return response;
    }

    private List<Lot> lotsOf(AccountHistory account) {
        return lotRepository.findByAccount_IdOrderByOpenedOnAsc(account.account().getId());
    }

    private static boolean holdsAny(AccountHistory account, Set<UUID> ids, LocalDate date) {
        Day day = account.on(date);
        return day != null && ids.stream().anyMatch(day.positions()::containsKey);
    }

    //Accounts

    private static Performance accountsPerformance(List<AccountHistory> accounts, Period period) {
        if (soldUnknownShares(accounts, period)) {
            return Performance.unknown(sum(accounts, account -> account.value(period.to())));
        }
        //Dividends stay on the account as cash, so they are part of its value and nothing is paid out
        return Performance.between(period.from(), period.to(), date -> sum(accounts, account -> account.value(date)),
                deposits(accounts, period), List.of(), InstrumentPerformance.income(accounts, null, period),
                sum(accounts, account -> account.taxes(null, period::covers)));
    }

    //Sales are added up over the year, dividends per instrument (BelkaTax). Worked out in PLN, as the law says.
    private static BigDecimal taxToPay(List<AccountHistory> accounts, int year) {
        if (accounts.isEmpty()) return BigDecimal.ZERO;
        return accounts.getFirst().fromPln(taxToPayInPln(accounts, year));
    }

    private static BigDecimal taxToPayInPln(List<AccountHistory> accounts, int year) {
        Predicate<LocalDate> inYear = date -> date.getYear() == year;
        List<AccountHistory> taxed = accounts.stream()
                .filter(account -> account.account().getAccountType().taxedEachYear()).toList();
        BigDecimal saleProfit = sum(taxed, account -> sum(
                account.sales().stream().filter(sale -> inYear.test(sale.getSoldOn()) && BelkaTax.isOwedOn(sale)).toList(),
                sale -> sale.getLot() == null ? null : sale.getProfitPln()));
        BigDecimal onDividends = sum(taxed, account -> {
            if (account.importing()) return null;
            List<UUID> paying = account.transactions(null, inYear)
                    .filter(transaction -> transaction.getInstrument() != null && !transaction.isTrade())
                    .map(transaction -> transaction.getInstrument().getId()).distinct().toList();
            return sum(paying, instrumentId -> BelkaTax.onDividends(
                    sum(account.income(instrumentId, inYear, FxRates.PLN), Flow::amount),
                    account.taxes(instrumentId, inYear, FxRates.PLN)));
        });
        return BelkaTax.of(saleProfit, onDividends);
    }

    //Per day, so that money moved from one account to another isn't counted as new
    private static List<Flow> deposits(List<AccountHistory> accounts, Period period) {
        return period.from().plusDays(1).datesUntil(period.to().plusDays(1))
                .map(date -> new Flow(date, minus(sum(accounts, account -> account.netDeposits(date)),
                        sum(accounts, account -> account.netDeposits(date.minusDays(1))))))
                .filter(flow -> flow.amount() == null || flow.amount().signum() != 0)
                .toList();
    }

    private static boolean soldUnknownShares(List<AccountHistory> accounts, Period period) {
        return accounts.stream().anyMatch(account -> account.soldUnknownShares(period, null));
    }

    private static List<PortfolioDayResponseDTO> days(List<AccountHistory> accounts, Period period, LocalDate first) {
        BigDecimal valueBefore = sum(accounts, account -> account.value(period.from()));
        //What was paid for shares without a known purchase is missing here, so the line would be far too low
        boolean incomplete = soldUnknownShares(accounts, period);
        BigDecimal depositsBefore = sum(accounts, account -> account.netDeposits(period.from()));
        LocalDate start = period.from().isBefore(first) ? first : period.from();

        return start.datesUntil(period.to().plusDays(1)).map(date -> {
            BigDecimal putIn = minus(sum(accounts, account -> account.netDeposits(date)), depositsBefore);
            PortfolioDayResponseDTO day = new PortfolioDayResponseDTO();
            day.setDate(date.toString());
            day.setValue(money(sum(accounts, account -> account.value(date))));
            day.setWithoutEarnings(incomplete ? null : money(addUnlessUnknown(valueBefore, putIn)));
            return day;
        }).toList();
    }

    //The value of one kind on each day, and what was paid for it in trades, from the start of the period
    private static List<PortfolioDayResponseDTO> kindDays(List<AccountHistory> accounts, Set<UUID> ids, Period period,
                                                          LocalDate first) {
        BigDecimal valueBefore = InstrumentPerformance.valueOf(accounts, ids, period.from());
        boolean incomplete = InstrumentPerformance.soldUnknownShares(accounts, ids, period);
        Map<LocalDate, List<Flow>> trades = InstrumentPerformance.trades(accounts, ids, period).stream()
                .collect(Collectors.groupingBy(Flow::date));
        LocalDate start = period.from().isBefore(first) ? first : period.from();

        List<PortfolioDayResponseDTO> days = new ArrayList<>();
        BigDecimal putIn = BigDecimal.ZERO;
        for (LocalDate date = period.from().plusDays(1); !date.isAfter(period.to()); date = date.plusDays(1)) {
            putIn = addUnlessUnknown(putIn, sum(trades.getOrDefault(date, List.of()), Flow::amount));
            if (date.isBefore(start)) continue;
            PortfolioDayResponseDTO day = new PortfolioDayResponseDTO();
            day.setDate(date.toString());
            day.setValue(money(InstrumentPerformance.valueOf(accounts, ids, date)));
            day.setWithoutEarnings(incomplete ? null : money(addUnlessUnknown(valueBefore, putIn)));
            days.add(day);
        }
        return days;
    }

    //only: the instruments of the chosen kind, or null for everything
    private static PortfolioAccountResponseDTO toAccountDTO(AccountHistory account, Period period, List<Lot> lots,
                                                            Set<UUID> only) {
        LocalDate firstDay = account.history().days().isEmpty()
                ? period.to() : account.history().days().getFirst().date();

        PortfolioAccountResponseDTO response = new PortfolioAccountResponseDTO();
        response.setAccountId(account.account().getId().toString());
        response.setPerformance((only == null ? accountsPerformance(List.of(account), period)
                : InstrumentPerformance.of(List.of(account), only, period)).toDTO());
        response.setPaidInThisYear(money(account.paidIn(period.to().getYear())));
        response.setCash(money(only == null ? account.cash(period.to()) : BigDecimal.ZERO));
        response.setImporting(account.importing());
        response.setMissingOlderTransactions(!account.importing() && (!account.history().cashIsComplete() || account.soldUnknownShares(period, null)));
        response.setTrend(trend(period, firstDay, only == null ? account::value
                : date -> InstrumentPerformance.valueOf(List.of(account), only, date)));
        response.setHoldings(account.importing() ? List.of() : holdings(account, period, lots, only));
        return response;
    }

    //Instruments

    //What is held at the end, by the kind the user gave it, or else our guess
    private Map<InstrumentType, Set<UUID>> heldByKind(UUID userId, List<AccountHistory> accounts, Period period) {
        Map<UUID, UserInstrument> choices = userInstrumentRepository.findByUserId(userId).stream()
                .collect(Collectors.toMap(choice -> choice.getInstrument().getId(), Function.identity()));
        Map<InstrumentType, Set<UUID>> held = new EnumMap<>(InstrumentType.class);
        for (AccountHistory account : accounts) {
            Day lastDay = account.on(period.to());
            if (lastDay == null) continue;
            account.history().transactions().stream().map(InvestmentTransaction::getInstrument)
                    .filter(instrument -> instrument != null && lastDay.positions().containsKey(instrument.getId()))
                    .forEach(instrument -> held.computeIfAbsent(
                            InstrumentDetails.of(instrument, choices.get(instrument.getId())).type(),
                            type -> new LinkedHashSet<>()).add(instrument.getId()));
        }
        return held;
    }

    private static List<PortfolioKindResponseDTO> kinds(Map<InstrumentType, Set<UUID>> held,
                                                        List<AccountHistory> accounts, Period period) {
        return held.entrySet().stream().map(kind -> {
            PortfolioKindResponseDTO response = new PortfolioKindResponseDTO();
            response.setInstrumentType(kind.getKey().name());
            response.setPerformance(InstrumentPerformance.of(accounts, kind.getValue(), period).toDTO());
            return response;
        }).toList();
    }

    //Only what is held at the end. What was sold is in the list of transactions.
    private static List<PortfolioHoldingResponseDTO> holdings(AccountHistory account, Period period, List<Lot> lots,
                                                              Set<UUID> only) {
        Day lastDay = account.on(period.to());
        if (lastDay == null) return List.of();
        Map<UUID, Instrument> instruments = new LinkedHashMap<>();
        account.history().transactions().stream().map(InvestmentTransaction::getInstrument)
                .filter(instrument -> instrument != null && lastDay.positions().containsKey(instrument.getId()))
                .filter(instrument -> only == null || only.contains(instrument.getId()))
                .forEach(instrument -> instruments.putIfAbsent(instrument.getId(), instrument));
        return instruments.values().stream()
                .sorted(Comparator.comparing(Instrument::getName))
                .map(instrument -> toHoldingDTO(account, instrument, period, lots))
                .toList();
    }

    private static PortfolioHoldingResponseDTO toHoldingDTO(AccountHistory account, Instrument instrument,
                                                            Period period, List<Lot> lots) {
        Position position = account.position(instrument.getId(), period.to());

        PortfolioHoldingResponseDTO response = new PortfolioHoldingResponseDTO();
        response.setInstrumentId(instrument.getId().toString());
        response.setName(instrument.getName());
        response.setTicker(instrument.getTicker());
        response.setQuantity(plain(position.quantity()));
        response.setPerformance(InstrumentPerformance.of(List.of(account), instrument.getId(), period).toDTO());
        BigDecimal cost = account.costOfHeld(instrument.getId(), lots, period.to());
        BigDecimal profit = minus(position.value(), cost);
        response.setHeldProfit(money(profit));
        response.setHeldReturnPct(Objects.toString(percent(profit, cost), null));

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
            response.setAveragePrice(plainOrNull(AveragePrice.of(List.of(account),
                    lots.stream().filter(lot -> lot.getInstrument().getId().equals(instrument.getId())).toList(),
                    account.sales().stream().filter(sale -> sale.getInstrument().getId().equals(instrument.getId())).toList(),
                    prices.splits(), price.currency()).on(period.to())));
        });
        response.setTrend(trend(period, period.from(), date -> prices.on(date)
                .flatMap(price -> account.history().rates()
                        .convertOn(price.amount(), price.currency(), account.currency(), date))
                .orElse(null)));
        return response;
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
}
