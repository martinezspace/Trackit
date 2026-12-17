package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.PerformanceResponseDTO;
import com.trackit.investmentservice.dto.PortfolioAccountResponseDTO;
import com.trackit.investmentservice.dto.PortfolioDayResponseDTO;
import com.trackit.investmentservice.dto.PortfolioHoldingResponseDTO;
import com.trackit.investmentservice.dto.PortfolioResponseDTO;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InvestmentTransaction;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;

import static com.trackit.investmentservice.service.AccountHistoryService.addUnlessUnknown;
import static com.trackit.investmentservice.service.Amounts.minus;
import static com.trackit.investmentservice.service.Amounts.money;
import static com.trackit.investmentservice.service.Amounts.plain;
import static com.trackit.investmentservice.service.Amounts.sum;

//Several accounts together over a period, in PLN. Worked out on request from the same days as the account history.
@Service
@RequiredArgsConstructor
public class PortfolioService {

    private static final int TREND_POINTS = 60;

    private final AccountHistoryLoader accountHistoryLoader;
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
        response.setPerformance(toResponseDTO(accountsPerformance(accounts, period), dividends(accounts, period)));
        response.setDays(nothingYet ? List.of() : days(accounts, period, first));
        response.setAccounts(accounts.stream().map(account -> toAccountDTO(account, period)).toList());
        return response;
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
                account.income(instrument.getId(), period::covers)));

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

        List<Flow> trades = account.transactions(instrumentId, period::covers)
                .filter(InvestmentTransaction::isTrade)
                .map(trade -> new Flow(trade.getTransactionDate(), account.inPln(trade)))
                .toList();
        return Performance.between(period.from(), period.to(),
                valueOf(account.position(instrumentId, period.from())), value, trades,
                account.income(instrumentId, period::covers), date -> account.position(instrumentId, date) != null);
    }

    //Nothing held is worth 0, while something held without a price is unknown
    private static BigDecimal valueOf(Position position) {
        return position == null ? BigDecimal.ZERO : position.value();
    }

    private static BigDecimal dividends(List<AccountHistory> accounts, Period period) {
        return sum(accounts, account -> account.importing() ? null : account.income(null, period::covers));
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

    private static boolean isZero(BigDecimal amount) {
        return amount != null && amount.signum() == 0;
    }
}
