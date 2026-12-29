package com.trackit.investmentservice.service;

import com.trackit.investmentservice.bonds.BondRepository;
import com.trackit.investmentservice.bonds.BondService;
import com.trackit.investmentservice.bonds.TreasuryBond;
import com.trackit.investmentservice.dto.BondDetailsResponseDTO;
import com.trackit.investmentservice.dto.InstrumentDayResponseDTO;
import com.trackit.investmentservice.dto.InstrumentPositionResponseDTO;
import com.trackit.investmentservice.dto.InstrumentTransactionResponseDTO;
import com.trackit.investmentservice.dto.PositionResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentDetails;
import com.trackit.investmentservice.model.InstrumentPrice;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.Lot;
import com.trackit.investmentservice.model.LotSale;
import com.trackit.investmentservice.repository.InstrumentRepository;
import com.trackit.investmentservice.repository.LotRepository;
import com.trackit.investmentservice.repository.PriceHistoryRepository;
import com.trackit.investmentservice.repository.StockSplitRepository;
import com.trackit.investmentservice.repository.UserInstrumentRepository;
import com.trackit.investmentservice.service.AccountHistoryService.Position;
import com.trackit.investmentservice.service.Performance.Flow;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.trackit.investmentservice.service.AccountHistoryService.addUnlessUnknown;
import static com.trackit.investmentservice.service.Amounts.minus;
import static com.trackit.investmentservice.service.Amounts.money;
import static com.trackit.investmentservice.service.Amounts.percent;
import static com.trackit.investmentservice.service.Amounts.plain;
import static com.trackit.investmentservice.service.Amounts.plainOrNull;
import static com.trackit.investmentservice.service.Amounts.sum;

//One instrument on the chosen accounts: its price over a period, and what the user has in it
@Service
@RequiredArgsConstructor
public class InstrumentPositionService {

    private final InstrumentRepository instrumentRepository;
    private final UserInstrumentRepository userInstrumentRepository;
    private final LotRepository lotRepository;
    private final PriceHistoryRepository priceHistoryRepository;
    private final StockSplitRepository stockSplitRepository;
    private final AccountHistoryLoader accountHistoryLoader;
    private final BondRepository bondRepository;
    private final Clock clock;

    //No accounts means all of them, closed ones too. from and to can be null: since the first known price, and until today.
    @Transactional(readOnly = true)
    public InstrumentPositionResponseDTO getPosition(UUID userId, UUID instrumentId, Collection<UUID> accountIds,
                                                     LocalDate from, LocalDate to, String currency) {
        LocalDate today = LocalDate.now(clock);
        LocalDate end = Period.end(from, to, today);
        Instrument instrument = instrumentRepository.findTradedBy(userId).stream()
                .filter(traded -> traded.getId().equals(instrumentId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Instrument Not Found: " + instrumentId));

        List<AccountHistory> accounts = accountHistoryLoader.load(userId, accountIds, currency);
        List<InvestmentTransaction> transactions = accounts.stream()
                .flatMap(account -> account.transactions(instrumentId, date -> true)).toList();
        List<Lot> lots = accounts.stream()
                .flatMap(account -> lotRepository.findByAccount_IdOrderByOpenedOnAsc(account.account().getId()).stream())
                .filter(lot -> lot.getInstrument().getId().equals(instrumentId)).toList();
        //What a closed account still held stopped counting with it
        Set<UUID> ended = accounts.stream().filter(account -> account.endedBefore(today))
                .map(account -> account.account().getId()).collect(Collectors.toSet());
        List<Lot> heldLots = lots.stream().filter(lot -> !ended.contains(lot.getAccount().getId())).toList();
        List<LotSale> sales = accounts.stream().flatMap(account -> account.sales().stream())
                .filter(sale -> sale.getInstrument().getId().equals(instrumentId)).toList();

        SplitHistory splits = new SplitHistory(
                stockSplitRepository.findByInstrument_IdOrderBySplitDateAsc(instrumentId));
        PriceTimeline prices = new PriceTimeline(priceHistoryRepository.findAllForInstruments(Set.of(instrumentId)),
                transactions.stream().filter(InvestmentTransaction::isTrade).toList(), splits.splits());
        InstrumentPrice newest = prices.on(end).orElse(null);
        String priceCurrency = newest == null ? null : newest.currency();
        AveragePrice average = AveragePrice.of(accounts, lots, sales, splits, priceCurrency);
        LocalDate start = start(from, transactions, prices, end);
        Period period = new Period(start, end);
        List<InstrumentDayResponseDTO> days = days(prices, average, priceCurrency, start, end);
        InstrumentDetails details = InstrumentDetails.of(instrument,
                userInstrumentRepository.findByUserIdAndInstrument_Id(userId, instrumentId).orElse(null));

        InstrumentPositionResponseDTO response = new InstrumentPositionResponseDTO();
        response.setInstrumentId(instrumentId.toString());
        response.setName(instrument.getName());
        response.setTicker(instrument.getTicker());
        response.setType(details.type().name());
        response.setConfirmed(details.confirmed());
        response.setImporting(accounts.stream().anyMatch(AccountHistory::importing));
        response.setHeldByAccountIds(lotRepository.findAccountsHolding(userId, instrumentId).stream()
                .map(UUID::toString).toList());
        if (newest != null) {
            response.setPrice(plain(newest.amount()));
            response.setPriceCurrency(priceCurrency);
            response.setPriceDate(newest.date().toString());
            response.setPriceSource(newest.source().name());
            response.setPriceChangePct(days.isEmpty() ? null
                    : changePct(new BigDecimal(days.getFirst().getPrice()), newest.amount()));
        }
        response.setDays(days);
        response.setPerformance(InstrumentPerformance.of(accounts, instrumentId, period).toDTO());
        InstrumentPrice latest = prices.latest().filter(price -> price.currency().equals(priceCurrency)).orElse(null);
        response.setPosition(position(accounts, instrumentId, heldLots, sales, average.on(today), latest, today));
        response.setTransactions(accounts.stream()
                .flatMap(account -> account.transactions(instrumentId, date -> true)
                        .map(transaction -> new Entry(account, transaction)))
                .sorted(Comparator.comparing(Entry::transaction, AccountHistory.NEWEST_FIRST))
                .map(entry -> toDTO(entry, splits, prices.latest().orElse(null), saleProfits(accounts, sales)))
                .toList());
        TreasuryBond bond = bondRepository.find(Set.of(instrumentId)).get(instrumentId);
        if (bond != null) response.setBond(bondDetails(bond, instrument, heldLots, accounts, today));
        return response;
    }

    private record Entry(AccountHistory account, InvestmentTransaction transaction) {}

    //Prices

    //The day before the first trade, so that it counts as put in. Prices often go back further.
    private static LocalDate start(LocalDate from, List<InvestmentTransaction> transactions, PriceTimeline prices,
                                   LocalDate end) {
        if (from != null) return from;
        return Stream.concat(
                        transactions.stream().map(transaction -> transaction.getTransactionDate().minusDays(1)),
                        prices.first().map(InstrumentPrice::date).stream())
                .filter(first -> first.isBefore(end)).min(Comparator.naturalOrder()).orElse(end);
    }

    private static List<InstrumentDayResponseDTO> days(PriceTimeline prices, AveragePrice average, String currency,
                                                       LocalDate start, LocalDate end) {
        return start.datesUntil(end.plusDays(1))
                .map(date -> {
                    InstrumentDayResponseDTO day = new InstrumentDayResponseDTO();
                    day.setDate(date.toString());
                    //Prices in another currency would make the line jump
                    day.setPrice(prices.on(date).filter(price -> price.currency().equals(currency))
                            .map(price -> plain(price.amount())).orElse(null));
                    day.setAveragePrice(plainOrNull(average.on(date)));
                    return day;
                })
                .dropWhile(day -> day.getPrice() == null)
                .toList();
    }

    //Position

    private static PositionResponseDTO position(List<AccountHistory> accounts, UUID instrumentId, List<Lot> lots,
                                                List<LotSale> sales, BigDecimal averagePrice, InstrumentPrice latest,
                                                LocalDate today) {
        BigDecimal value = sum(accounts, account -> {
            if (account.importing()) return null;
            Position position = account.position(instrumentId, today);
            return position == null ? BigDecimal.ZERO : position.value();
        });
        Map<UUID, AccountHistory> byId = byId(accounts);
        BigDecimal cost = sum(lots, lot -> byId.get(lot.getAccount().getId()).remainingCost(lot));
        BigDecimal profit = minus(value, cost);
        //The profit of shares without a known purchase can't be known either
        BigDecimal realised = sum(sales, sale -> byId.get(sale.getAccount().getId()).profit(sale));
        BigDecimal dividends = sum(accounts, account -> account.importing() ? null
                : sum(account.income(instrumentId, date -> true), Flow::amount));
        List<LotSale> unknown = sales.stream().filter(sale -> sale.getLot() == null).toList();

        PositionResponseDTO response = new PositionResponseDTO();
        response.setQuantity(plain(sum(lots, Lot::getRemaining)));
        response.setValue(money(value));
        response.setCost(money(cost));
        response.setProfit(money(profit));
        response.setProfitPct(Objects.toString(percent(profit, cost), null));
        response.setRealisedProfit(money(realised));
        response.setDividends(money(dividends));
        response.setRealised(money(addUnlessUnknown(realised, dividends)));
        response.setTotalProfit(money(addUnlessUnknown(addUnlessUnknown(profit, realised), dividends)));
        taxes(response, accounts, instrumentId, lots, sales, today);
        response.setAveragePrice(plainOrNull(averagePrice));
        response.setPrice(latest == null ? null : plain(latest.amount()));
        response.setSharePct(Objects.toString(percent(value, sum(accounts, account -> account.value(today))), null));
        response.setSoldWithoutPurchase(plain(sum(unknown, LotSale::getQuantity)));
        return response;
    }

    private static Map<UUID, AccountHistory> byId(List<AccountHistory> accounts) {
        return accounts.stream().collect(Collectors.toMap(account -> account.account().getId(), account -> account));
    }

    //Only on accounts taxed each year, and only this calendar year's sales and dividends.
    //Worked out in PLN, as the law says, then shown at today's rate.
    private static void taxes(PositionResponseDTO response, List<AccountHistory> accounts, UUID instrumentId,
                              List<Lot> lots, List<LotSale> sales, LocalDate today) {
        List<AccountHistory> taxed = accounts.stream()
                .filter(account -> account.account().getAccountType().taxedEachYear()).toList();
        Set<UUID> taxedIds = taxed.stream().map(account -> account.account().getId()).collect(Collectors.toSet());
        Predicate<LocalDate> thisYear = date -> date.getYear() == today.getYear();

        BigDecimal saleProfit = sum(sales.stream()
                        .filter(sale -> taxedIds.contains(sale.getAccount().getId()) && thisYear.test(sale.getSoldOn()))
                        .filter(BelkaTax::isOwedOn)
                        .toList(),
                sale -> sale.getLot() == null ? null : sale.getProfitPln());
        BigDecimal dividends = sum(taxed, account -> account.importing() ? null
                : sum(account.income(instrumentId, thisYear, FxRates.PLN), Flow::amount));
        BigDecimal taxTaken = sum(taxed, account -> account.taxes(instrumentId, thisYear, FxRates.PLN));
        BigDecimal value = sum(taxed, account -> {
            if (account.importing()) return null;
            Position position = account.position(instrumentId, today);
            return position == null ? BigDecimal.ZERO : position.value();
        });
        BigDecimal costPln = sum(lots.stream().filter(lot -> taxedIds.contains(lot.getAccount().getId())).toList(),
                Lot::getRemainingCostPln);

        if (accounts.isEmpty()) return;
        AccountHistory any = accounts.getFirst();
        response.setTaxThisYear(money(any.fromPln(BelkaTax.of(saleProfit, dividends, taxTaken))));
        response.setTaxIfSold(money(any.fromPln(BelkaTax.ifSold(minus(any.toPln(value), costPln)))));
    }

    //Treasury bonds

    private static BondDetailsResponseDTO bondDetails(TreasuryBond bond, Instrument instrument, List<Lot> lots,
                                                      List<AccountHistory> accounts, LocalDate today) {
        BondDetailsResponseDTO response = new BondDetailsResponseDTO();
        response.setSeries(instrument.getTicker());
        response.setKind(bond.kind().name());
        response.setBoughtOn(bond.boughtOn().toString());
        response.setMaturesOn(bond.maturesOn().toString());
        response.setBasedOn(bond.kind().basedOn().name());
        response.setPaysOut(bond.kind().paysOut());
        response.setMarginPct(bond.terms() == null ? null : BondService.percent(bond.terms().margin()));
        if (today.isBefore(bond.maturesOn())) {
            int period = bond.periodOn(today);
            response.setRatePct(BondService.percent(bond.rate(period)));
            response.setRateUntil(bond.startOf(period + 1).toString());
        }

        BigDecimal worth = bond.worthOn(today).orElse(null);
        BigDecimal feeOfOne = bond.feeOn(today).orElse(null);
        List<Lot> held = lots.stream().filter(lot -> lot.getRemaining().signum() > 0).toList();
        if (held.isEmpty() || worth == null || feeOfOne == null || !bond.canBeRedeemedOn(today)) return response;

        BigDecimal fee = sum(held, lot -> feeOfOne.multiply(lot.getRemaining()));
        BigDecimal tax = sum(held, lot -> !lot.getAccount().getAccountType().taxedEachYear() ? BigDecimal.ZERO
                : TreasuryBond.taxOn(worth.subtract(feeOfOne).multiply(lot.getRemaining()).subtract(lot.getRemainingCost())));
        BigDecimal amount = sum(held, lot -> worth.multiply(lot.getRemaining())).subtract(fee).subtract(tax);
        AccountHistory any = accounts.getFirst();
        response.setFeeIfRedeemed(money(any.fromPln(fee)));
        response.setTaxIfRedeemed(money(any.fromPln(tax)));
        response.setAmountIfRedeemed(money(any.fromPln(amount)));
        return response;
    }

    //Transactions

    //Per sale transaction. A sale is split over every purchase it sold from.
    private static Map<UUID, BigDecimal> saleProfits(List<AccountHistory> accounts, List<LotSale> sales) {
        Map<UUID, AccountHistory> byId = byId(accounts);
        Map<UUID, BigDecimal> profits = new HashMap<>();
        for (LotSale sale : sales) {
            if (sale.getSaleTransaction() == null || sale.isMovedOut()) continue;
            UUID id = sale.getSaleTransaction().getId();
            BigDecimal profit = byId.get(sale.getAccount().getId()).profit(sale);
            profits.put(id, profits.containsKey(id) ? addUnlessUnknown(profits.get(id), profit) : profit);
        }
        return profits;
    }

    private static InstrumentTransactionResponseDTO toDTO(Entry entry, SplitHistory splits, InstrumentPrice newest,
                                                          Map<UUID, BigDecimal> saleProfits) {
        InvestmentTransaction transaction = entry.transaction();
        LocalDate date = transaction.getTransactionDate();

        InstrumentTransactionResponseDTO response = new InstrumentTransactionResponseDTO();
        response.setId(transaction.getId().toString());
        response.setAccountId(entry.account().account().getId().toString());
        response.setType(transaction.getTransactionType().name());
        response.setDate(date.toString());
        response.setQuantity(plainOrNull(transaction.getQuantity()));
        response.setPrice(plainOrNull(transaction.getPrice()));
        response.setPriceCurrency(transaction.getPriceCurrency());
        response.setAmount(money(transaction.getAmount()));
        response.setCurrency(transaction.getCurrency());
        FxRates rates = entry.account().history().rates();
        String main = entry.account().currency();
        response.setConvertedAmount(rates.convertTrade(transaction.getAmount(), transaction.getCurrency(), main, date)
                .map(Amounts::money).orElse(null));
        if (!main.equals(transaction.getCurrency())) {
            response.setExchangeRate(rates.convertTrade(BigDecimal.ONE, transaction.getCurrency(), main, date)
                    .map(Amounts::plain).orElse(null));
        }
        response.setFee(money(transaction.getFee()));
        response.setTax(money(transaction.getTax()));
        response.setTaxCurrency(transaction.getTaxCurrency());
        if (transaction.isPurchase() && transaction.getPrice() != null
                && newest != null && newest.currency().equals(transaction.getPriceCurrency())) {
            response.setPriceChangePct(changePct(splits.priceToday(transaction.getPrice(), date), newest.amount()));
        }
        response.setImportId(transaction.getBatch() == null ? null : transaction.getBatch().getId().toString());
        response.setSaleProfit(money(saleProfits.get(transaction.getId())));
        return response;
    }

    //Helpers

    private static String changePct(BigDecimal before, BigDecimal now) {
        return before.signum() <= 0 ? null : now.subtract(before).multiply(BigDecimal.valueOf(100))
                .divide(before, 2, RoundingMode.HALF_UP).toPlainString();
    }
}
