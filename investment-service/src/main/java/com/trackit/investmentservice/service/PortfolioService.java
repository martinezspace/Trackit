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
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static com.trackit.investmentservice.service.AccountHistoryService.addUnlessUnknown;
import static com.trackit.investmentservice.service.Amounts.minus;
import static com.trackit.investmentservice.service.Amounts.money;
import static com.trackit.investmentservice.service.Amounts.plain;
import static com.trackit.investmentservice.service.Amounts.plainOrNull;
import static com.trackit.investmentservice.service.Amounts.sum;

//Several accounts together over a period, in PLN. Worked out on request from the same days as the account history.
@Service
@RequiredArgsConstructor
public class PortfolioService {

    private static final int TREND_POINTS = 60;

    private final AccountHistoryLoader accountHistoryLoader;
    private final LotRepository lotRepository;
    private final UserInstrumentRepository userInstrumentRepository;
    private final Clock clock;

    //No accounts means all open ones. from and to can be null: since the first transaction, and until today.
    @Transactional(readOnly = true)
    public PortfolioResponseDTO getPortfolio(UUID userId, Collection<UUID> accountIds, LocalDate from, LocalDate to) {
        LocalDate end = Period.end(from, to, LocalDate.now(clock));
        List<AccountHistory> accounts = accountHistoryLoader.load(userId, accountIds);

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
        response.setPerformance(accountsPerformance(accounts, period).toDTO());
        response.setTaxToPay(money(taxToPay(accounts, end.getYear())));
        response.setDays(nothingYet ? List.of() : days(accounts, period, first));
        response.setAccounts(accounts.stream().map(account -> toAccountDTO(account, period,
                lotRepository.findByAccount_IdOrderByOpenedOnAsc(account.account().getId()))).toList());
        response.setKinds(kinds(userId, accounts, period));
        response.setCash(money(sum(accounts, account -> account.cash(period.to()))));
        return response;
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

    //Sales are added up over the year, dividends per instrument (BelkaTax)
    private static BigDecimal taxToPay(List<AccountHistory> accounts, int year) {
        Predicate<LocalDate> inYear = date -> date.getYear() == year;
        List<AccountHistory> taxed = accounts.stream()
                .filter(account -> account.account().getAccountType().taxedEachYear()).toList();
        BigDecimal saleProfit = sum(taxed, account -> sum(
                account.sales().stream().filter(sale -> inYear.test(sale.getSoldOn())).toList(),
                sale -> sale.getLot() == null ? null : sale.getProfitPln()));
        BigDecimal onDividends = sum(taxed, account -> {
            if (account.importing()) return null;
            List<UUID> paying = account.transactions(null, inYear)
                    .filter(transaction -> transaction.getInstrument() != null && !transaction.isTrade())
                    .map(transaction -> transaction.getInstrument().getId()).distinct().toList();
            return sum(paying, instrumentId -> BelkaTax.onDividends(
                    sum(account.income(instrumentId, inYear), Flow::amount), account.taxes(instrumentId, inYear)));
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

    private static PortfolioAccountResponseDTO toAccountDTO(AccountHistory account, Period period, List<Lot> lots) {
        LocalDate firstDay = account.history().days().isEmpty()
                ? period.to() : account.history().days().getFirst().date();

        PortfolioAccountResponseDTO response = new PortfolioAccountResponseDTO();
        response.setAccountId(account.account().getId().toString());
        response.setPerformance(accountsPerformance(List.of(account), period).toDTO());
        response.setPaidInThisYear(money(account.paidIn(period.to().getYear())));
        response.setCash(money(account.cash(period.to())));
        response.setImporting(account.importing());
        response.setMissingOlderTransactions(!account.importing() && (!account.history().cashIsComplete() || account.soldUnknownShares(period, null)));
        response.setTrend(trend(period, firstDay, account::value));
        response.setHoldings(account.importing() ? List.of() : holdings(account, period, lots));
        return response;
    }

    //Instruments

    //What is held at the end, by the kind the user gave it, or else our guess
    private List<PortfolioKindResponseDTO> kinds(UUID userId, List<AccountHistory> accounts, Period period) {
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
        return held.entrySet().stream().map(kind -> {
            PortfolioKindResponseDTO response = new PortfolioKindResponseDTO();
            response.setInstrumentType(kind.getKey().name());
            response.setPerformance(InstrumentPerformance.of(accounts, kind.getValue(), period).toDTO());
            return response;
        }).toList();
    }

    //Only what is held at the end. What was sold is in the list of transactions.
    private static List<PortfolioHoldingResponseDTO> holdings(AccountHistory account, Period period, List<Lot> lots) {
        Day lastDay = account.on(period.to());
        if (lastDay == null) return List.of();
        Map<UUID, Instrument> instruments = new LinkedHashMap<>();
        account.history().transactions().stream().map(InvestmentTransaction::getInstrument)
                .filter(instrument -> instrument != null && lastDay.positions().containsKey(instrument.getId()))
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
            response.setAveragePrice(plainOrNull(AveragePrice.of(
                    lots.stream().filter(lot -> lot.getInstrument().getId().equals(instrument.getId())).toList(),
                    account.sales().stream().filter(sale -> sale.getInstrument().getId().equals(instrument.getId())).toList(),
                    prices.splits(), price.currency()).on(period.to())));
        });
        response.setTrend(trend(period, period.from(), date -> prices.on(date)
                .flatMap(price -> account.history().rates()
                        .convertOn(price.amount(), price.currency(), FxRates.PLN, date))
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
