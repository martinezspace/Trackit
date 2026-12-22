package com.trackit.investmentservice.service;

import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.Lot;
import com.trackit.investmentservice.model.LotSale;
import com.trackit.investmentservice.model.StockSplit;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

//Every purchase opens a lot. A sale uses up the lot the broker says was sold,
//or the oldest ones (first in, first out) when the broker doesn't say. Shares moved to another broker leave the same
//way, but at what they cost, so nothing is earned on them here.
//Works on the trades of one instrument in one account
class LotCalculator {

    private static final int AMOUNT_SCALE = 4;

    //Brokers round the new quantity after a split in their own way
    private static final BigDecimal SPLIT_ROUNDING = new BigDecimal("0.0001");

    //Without a time, purchases count from the start of the day and sales from the end,
    //so that a sale can use what was bought the same day
    private static final Comparator<InvestmentTransaction> TRADE_ORDER = Comparator
            .comparing(InvestmentTransaction::getTransactionDate)
            .thenComparing(LotCalculator::timeOf)
            .thenComparing(trade -> trade.isPurchase() ? 0 : 1)
            //Only to get the same result every time
            .thenComparing(InvestmentTransaction::getExternalId, Comparator.nullsLast(Comparator.naturalOrder()));

    private final InvestmentAccount account;
    private final FxRates rates;
    private final Deque<StockSplit> upcomingSplits;
    private final List<Lot> lots = new ArrayList<>();
    private final List<LotSale> sales = new ArrayList<>();
    private boolean hadSplit;

    private LotCalculator(InvestmentAccount account, List<StockSplit> splits, FxRates rates) {
        this.account = account;
        this.rates = rates;
        this.upcomingSplits = splits.stream()
                .sorted(Comparator.comparing(StockSplit::getSplitDate))
                .collect(Collectors.toCollection(ArrayDeque::new));
    }

    record Result(List<Lot> lots, List<LotSale> sales) {}

    static Result calculate(InvestmentAccount account, List<InvestmentTransaction> trades, List<StockSplit> splits,
                            FxRates rates) {
        LotCalculator calculator = new LotCalculator(account, splits, rates);
        trades.stream().sorted(TRADE_ORDER).forEach(trade -> {
            calculator.applySplitsUntil(trade.getTransactionDate());
            if (trade.isPurchase()) {
                calculator.buy(trade);
            } else {
                calculator.sell(trade);
            }
        });
        calculator.applySplitsUntil(LocalDate.MAX);
        return new Result(calculator.lots, calculator.sales);
    }

    //Trades on the day of the split are already in new shares. What was paid for a lot stays the same.
    private void applySplitsUntil(LocalDate date) {
        while (!upcomingSplits.isEmpty() && !upcomingSplits.peek().getSplitDate().isAfter(date)) {
            StockSplit split = upcomingSplits.poll();
            for (Lot lot : lots) {
                lot.setQuantity(split.toNewQuantity(lot.getQuantity()));
                lot.setRemaining(split.toNewQuantity(lot.getRemaining()));
            }
            hadSplit = true;
        }
    }

    private void buy(InvestmentTransaction trade) {
        Lot lot = new Lot();
        lot.setAccount(account);
        lot.setInstrument(trade.getInstrument());
        lot.setTransaction(trade);
        lot.setOpenedOn(trade.getTransactionDate());
        lot.setQuantity(trade.getQuantity());
        lot.setRemaining(trade.getQuantity());
        lot.setCurrency(account.getCurrency());
        lot.setCost(amountIn(account.getCurrency(), trade));
        lot.setRemainingCost(lot.getCost());
        lot.setCostPln(amountIn(FxRates.PLN, trade));
        lot.setRemainingCostPln(lot.getCostPln());
        lots.add(lot);
    }

    private void sell(InvestmentTransaction trade) {
        List<Lot> sellable = lotsFor(trade);
        BigDecimal toSell = withoutSplitRounding(trade.getQuantity(), sellable);
        BigDecimal proceeds = amountIn(account.getCurrency(), trade);
        BigDecimal proceedsPln = amountIn(FxRates.PLN, trade);

        for (Lot lot : sellable) {
            if (toSell.signum() == 0) return;
            if (lot.getRemaining().signum() == 0) continue;

            BigDecimal quantity = toSell.min(lot.getRemaining());
            LotSale sale = newSale(trade, quantity);
            sale.setLot(lot);

            sale.setCost(share(lot.getRemainingCost(), quantity, lot.getRemaining()));
            sale.setProceeds(trade.isMovedOut() ? sale.getCost() : share(proceeds, quantity, toSell));
            sale.setProfit(subtract(sale.getProceeds(), sale.getCost()));

            sale.setCostPln(share(lot.getRemainingCostPln(), quantity, lot.getRemaining()));
            sale.setProceedsPln(trade.isMovedOut() ? sale.getCostPln() : share(proceedsPln, quantity, toSell));
            sale.setProfitPln(subtract(sale.getProceedsPln(), sale.getCostPln()));
            sales.add(sale);

            //Shares are always taken from what is left, so rounding can never add up to a difference
            if (!trade.isMovedOut()) {
                proceeds = subtract(proceeds, sale.getProceeds());
                proceedsPln = subtract(proceedsPln, sale.getProceedsPln());
            }
            toSell = toSell.subtract(quantity);
            lot.setRemainingCost(subtract(lot.getRemainingCost(), sale.getCost()));
            lot.setRemainingCostPln(subtract(lot.getRemainingCostPln(), sale.getCostPln()));
            lot.setRemaining(lot.getRemaining().subtract(quantity));
        }

        //Sold more than was ever bought, or from a purchase that isn't known: the purchase is missing, so its cost and profit stay unknown
        if (toSell.signum() > 0) {
            LotSale sale = newSale(trade, toSell);
            sale.setProceeds(proceeds);
            sale.setProceedsPln(proceedsPln);
            sales.add(sale);
        }
    }

    //When the broker names the purchase, no other lot may be used, even if that purchase isn't known:
    //it was probably moved here from another broker, and the other lots are still held
    private List<Lot> lotsFor(InvestmentTransaction sale) {
        if (sale.getPositionId() == null) return lots;
        List<Lot> named = lots.stream().filter(lot -> isPosition(lot, sale.getPositionId())).toList();
        if (named.isEmpty() || sale.getQuantity().subtract(remainingOf(named)).compareTo(SPLIT_ROUNDING) <= 0) {
            return named;
        }

        //XTB can book one order as two purchases, whole shares and a fraction, and name only one when selling both
        InvestmentTransaction order = named.get(0).getTransaction();
        Stream<Lot> restOfOrder = lots.stream()
                .filter(lot -> !isPosition(lot, sale.getPositionId()) && isSameOrder(lot.getTransaction(), order));
        return Stream.concat(named.stream(), restOfOrder).toList();
    }

    private static boolean isPosition(Lot lot, String positionId) {
        return positionId.equals(lot.getTransaction().getPositionId());
    }

    private static boolean isSameOrder(InvestmentTransaction a, InvestmentTransaction b) {
        return a.getTransactionDate().equals(b.getTransactionDate())
                && a.getPrice() != null && b.getPrice() != null && a.getPrice().compareTo(b.getPrice()) == 0;
    }

    private static BigDecimal remainingOf(List<Lot> lots) {
        return lots.stream().map(Lot::getRemaining).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    //Selling everything after a split should leave neither a crumb nor a missing purchase
    private BigDecimal withoutSplitRounding(BigDecimal quantity, List<Lot> sellable) {
        if (!hadSplit) return quantity;
        BigDecimal held = remainingOf(sellable);
        boolean sellsEverything = held.signum() > 0
                && held.subtract(quantity).abs().compareTo(SPLIT_ROUNDING) <= 0;
        return sellsEverything ? held : quantity;
    }

    private LotSale newSale(InvestmentTransaction trade, BigDecimal quantity) {
        LotSale sale = new LotSale();
        sale.setAccount(account);
        sale.setInstrument(trade.getInstrument());
        sale.setSaleTransaction(trade);
        sale.setSoldOn(trade.getTransactionDate());
        sale.setQuantity(quantity);
        sale.setCurrency(account.getCurrency());
        return sale;
    }

    //Null when the exchange rate is missing
    private BigDecimal amountIn(String currency, InvestmentTransaction trade) {
        return rates.convertTrade(trade.getAmount(), trade.getCurrency(), currency, trade.getTransactionDate())
                .map(amount -> amount.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP))
                .orElse(null);
    }

    private static BigDecimal share(BigDecimal total, BigDecimal part, BigDecimal whole) {
        if (total == null || part.compareTo(whole) == 0) return total;
        return total.multiply(part).divide(whole, AMOUNT_SCALE, RoundingMode.HALF_UP);
    }

    private static BigDecimal subtract(BigDecimal a, BigDecimal b) {
        return a == null || b == null ? null : a.subtract(b);
    }

    private static LocalTime timeOf(InvestmentTransaction trade) {
        if (trade.getTransactionTime() != null) return trade.getTransactionTime();
        return trade.isPurchase() ? LocalTime.MIN : LocalTime.MAX;
    }
}
