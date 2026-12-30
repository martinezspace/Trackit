package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.HoldingResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.fx.FxRateService;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.mapper.HoldingMapper;
import com.trackit.investmentservice.model.BrokerFormat;
import com.trackit.investmentservice.model.Holding;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentDetails;
import com.trackit.investmentservice.model.InstrumentPrice;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.Lot;
import com.trackit.investmentservice.model.LotSale;
import com.trackit.investmentservice.model.PriceHistory;
import com.trackit.investmentservice.model.StockSplit;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.investmentservice.model.UserInstrument;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.repository.LotRepository;
import com.trackit.investmentservice.repository.LotSaleRepository;
import com.trackit.investmentservice.repository.PriceHistoryRepository;
import com.trackit.investmentservice.repository.StockSplitRepository;
import com.trackit.investmentservice.repository.UserInstrumentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@RequiredArgsConstructor
public class HoldingService {

    private final InvestmentAccountRepository investmentAccountRepository;
    private final InvestmentTransactionRepository transactionRepository;
    private final LotRepository lotRepository;
    private final LotSaleRepository lotSaleRepository;
    private final PriceHistoryRepository priceHistoryRepository;
    private final StockSplitRepository stockSplitRepository;
    private final UserInstrumentRepository userInstrumentRepository;
    private final FxRateService fxRateService;
    private final HoldingMapper holdingMapper;

    //Queries

    //Includes instruments that were sold completely, because they still have a realized profit
    @Transactional(readOnly = true)
    public List<HoldingResponseDTO> getAllHoldingsForAccount(UUID accountId, UUID userId) {
        return calculateHoldings(verifyAccountOwnership(accountId, userId)).stream()
                .map(holdingMapper::toResponseDTO)
                .toList();
    }

    //Get holding for a specific instrument in an account
    @Transactional(readOnly = true)
    public HoldingResponseDTO getHoldingByInstrument(UUID accountId, UUID instrumentId, UUID userId) {
        return calculateHoldings(verifyAccountOwnership(accountId, userId)).stream()
                .filter(holding -> holding.instrument().getId().equals(instrumentId))
                .findFirst()
                .map(holdingMapper::toResponseDTO)
                .orElseThrow(() -> new ResourceNotFoundException("Holding Not Found For Instrument: " + instrumentId));
    }

    //Recalculation

    //Rebuilds every lot of the account. Call it after any change to its transactions.
    @Transactional
    public void recalculateHoldings(UUID accountId) {
        //Locked, so that two recalculations of one account wait for each other
        InvestmentAccount account = investmentAccountRepository.findAndLockById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Account Not Found: " + accountId));

        Set<TransactionType> matched = transactionRepository.findTypes(accountId, BrokerFormat.OTHER);
        account.setOnlyTrades(!matched.isEmpty() && matched.stream().noneMatch(ImportMatchService.MONEY::contains));

        applyMerges(account);
        List<InvestmentTransaction> trades = findTrades(accountId);

        FxRates rates = loadRates(account, trades.stream().map(InvestmentTransaction::getCurrency));

        lotSaleRepository.deleteForAccount(accountId);
        lotRepository.deleteForAccount(accountId);
        Map<Instrument, List<InvestmentTransaction>> tradesByInstrument =
                byInstrument(trades, InvestmentTransaction::getInstrument);
        Map<Instrument, List<StockSplit>> splits = findSplits(tradesByInstrument.keySet());
        tradesByInstrument.forEach((instrument, instrumentTrades) -> {
            LotCalculator.Result result = LotCalculator.calculate(
                    account, instrumentTrades, splits.getOrDefault(instrument, List.of()), rates);
            lotRepository.saveAll(result.lots());
            lotSaleRepository.saveAll(result.sales());
        });
    }

    //Helpers

    //Imports save what the file says, so new transactions of a merged instrument still have to be moved
    private void applyMerges(InvestmentAccount account) {
        Map<UUID, Instrument> merges = userInstrumentRepository.findByUserIdAndMergedIntoIsNotNull(account.getUserId())
                .stream()
                .collect(Collectors.toMap(choice -> choice.getInstrument().getId(), UserInstrument::getMergedInto));
        if (merges.isEmpty()) return;
        transactionRepository.findByAccount_IdAndInstrument_IdIn(account.getId(), merges.keySet())
                .forEach(transaction -> transaction.moveTo(merges.get(transaction.getInstrument().getId())));
    }

    private List<Holding> calculateHoldings(InvestmentAccount account) {
        Map<Instrument, List<Lot>> lots = byInstrument(
                lotRepository.findByAccount_IdOrderByOpenedOnAsc(account.getId()), Lot::getInstrument);
        Map<Instrument, List<LotSale>> sales = byInstrument(
                lotSaleRepository.findByAccount_Id(account.getId()), LotSale::getInstrument);

        Set<Instrument> instruments = new HashSet<>(lots.keySet());
        instruments.addAll(sales.keySet());
        if (instruments.isEmpty()) return List.of();

        Map<Instrument, InstrumentPrice> prices = findLatestPrices(account, instruments);
        FxRates rates = loadRates(account, prices.values().stream().map(InstrumentPrice::currency));

        Map<UUID, UserInstrument> choices = userInstrumentRepository.findByUserId(account.getUserId()).stream()
                .collect(Collectors.toMap(choice -> choice.getInstrument().getId(), Function.identity()));

        return instruments.stream()
                .sorted(Comparator.comparing(Instrument::getName))
                .map(instrument -> toHolding(account, instrument,
                        InstrumentDetails.of(instrument, choices.get(instrument.getId())),
                        lots.getOrDefault(instrument, List.of()),
                        sales.getOrDefault(instrument, List.of()),
                        prices.get(instrument), rates))
                .toList();
    }

    private Holding toHolding(InvestmentAccount account, Instrument instrument, InstrumentDetails details,
                              List<Lot> lots, List<LotSale> sales, InstrumentPrice price, FxRates rates) {
        BigDecimal quantity = sum(lots, Lot::getRemaining);
        List<LotSale> knownSales = sales.stream().filter(sale -> sale.getLot() != null).toList();
        List<LotSale> unknownSales = sales.stream().filter(sale -> sale.getLot() == null).toList();

        return new Holding(account.getId(), instrument, details, quantity, sum(unknownSales, LotSale::getQuantity),
                price,
                new Holding.Amounts(account.getCurrency(), sum(lots, Lot::getRemainingCost),
                        valueIn(account.getCurrency(), quantity, price, rates), sum(knownSales, LotSale::getProfit)),
                new Holding.Amounts(FxRates.PLN, sum(lots, Lot::getRemainingCostPln),
                        valueIn(FxRates.PLN, quantity, price, rates), sum(knownSales, LotSale::getProfitPln)));
    }

    private List<InvestmentTransaction> findTrades(UUID accountId) {
        return transactionRepository.findByAccount_IdAndCancelledAtIsNull(accountId).stream()
                .filter(InvestmentTransaction::isTrade)
                .toList();
    }

    //Without an entry for instruments that have no price at all
    private Map<Instrument, InstrumentPrice> findLatestPrices(InvestmentAccount account, Set<Instrument> instruments) {
        Map<Instrument, List<PriceHistory>> marketPrices = byInstrument(
                priceHistoryRepository.findLatestForInstruments(instruments.stream().map(Instrument::getId).toList()),
                price -> price.getListing().getInstrument());
        Map<Instrument, List<InvestmentTransaction>> trades =
                byInstrument(findTrades(account.getId()), InvestmentTransaction::getInstrument);
        Map<Instrument, List<StockSplit>> splits = findSplits(instruments);

        Map<Instrument, InstrumentPrice> prices = new HashMap<>();
        for (Instrument instrument : instruments) {
            new PriceTimeline(marketPrices.getOrDefault(instrument, List.of()),
                    trades.getOrDefault(instrument, List.of()), splits.getOrDefault(instrument, List.of()))
                    .latest().ifPresent(price -> prices.put(instrument, price));
        }
        return prices;
    }

    private Map<Instrument, List<StockSplit>> findSplits(Collection<Instrument> instruments) {
        return byInstrument(stockSplitRepository.findByInstrument_IdInOrderBySplitDateAsc(
                instruments.stream().map(Instrument::getId).toList()), StockSplit::getInstrument);
    }

    private BigDecimal valueIn(String currency, BigDecimal quantity, InstrumentPrice price, FxRates rates) {
        if (quantity.signum() == 0) return BigDecimal.ZERO;
        if (price == null) return null;
        return rates.convertNow(quantity.multiply(price.amount()), price.currency(), currency)
                .map(value -> value.setScale(4, RoundingMode.HALF_UP))
                .orElse(null);
    }

    private FxRates loadRates(InvestmentAccount account, Stream<String> currencies) {
        Set<String> needed = currencies.collect(Collectors.toSet());
        needed.add(account.getCurrency());
        needed.remove(FxRates.PLN);
        return fxRateService.load(needed);
    }

    private static <T> Map<Instrument, List<T>> byInstrument(Collection<T> items, Function<T, Instrument> instrument) {
        return items.stream().collect(Collectors.groupingBy(instrument, LinkedHashMap::new, Collectors.toList()));
    }

    //One unknown amount makes the whole sum unknown
    private static <T> BigDecimal sum(List<T> items, Function<T, BigDecimal> amount) {
        BigDecimal sum = BigDecimal.ZERO;
        for (T item : items) {
            BigDecimal value = amount.apply(item);
            if (value == null) return null;
            sum = sum.add(value);
        }
        return sum;
    }

    private InvestmentAccount verifyAccountOwnership(UUID accountId, UUID userId) {
        return investmentAccountRepository.findByIdAndUserId(accountId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Account Not Found: " + accountId));
    }
}
