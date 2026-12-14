package com.trackit.investmentservice.service;

import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.Lot;
import com.trackit.investmentservice.model.LotSale;
import com.trackit.investmentservice.model.TransactionType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

//First in, first out: every purchase opens a lot, every sale uses up the oldest lots first
//Works on the trades of one instrument in one account
class LotCalculator {

    private static final int AMOUNT_SCALE = 4;

    //Without a time, purchases count from the start of the day and sales from the end,
    //so that a sale can use what was bought the same day
    private static final Comparator<InvestmentTransaction> TRADE_ORDER = Comparator
            .comparing(InvestmentTransaction::getTransactionDate)
            .thenComparing(LotCalculator::timeOf)
            .thenComparing(trade -> trade.getTransactionType() == TransactionType.BUY ? 0 : 1)
            //Only to get the same result every time
            .thenComparing(InvestmentTransaction::getExternalId, Comparator.nullsLast(Comparator.naturalOrder()));

    private final InvestmentAccount account;
    private final FxRates rates;
    private final List<Lot> lots = new ArrayList<>();
    private final List<LotSale> sales = new ArrayList<>();

    private LotCalculator(InvestmentAccount account, FxRates rates) {
        this.account = account;
        this.rates = rates;
    }

    record Result(List<Lot> lots, List<LotSale> sales) {}

    static Result calculate(InvestmentAccount account, List<InvestmentTransaction> trades, FxRates rates) {
        LotCalculator calculator = new LotCalculator(account, rates);
        trades.stream().sorted(TRADE_ORDER).forEach(trade -> {
            if (trade.getTransactionType() == TransactionType.BUY) {
                calculator.buy(trade);
            } else {
                calculator.sell(trade);
            }
        });
        return new Result(calculator.lots, calculator.sales);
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
        BigDecimal toSell = trade.getQuantity();
        BigDecimal proceeds = amountIn(account.getCurrency(), trade);
        BigDecimal proceedsPln = amountIn(FxRates.PLN, trade);

        for (Lot lot : lots) {
            if (toSell.signum() == 0) return;
            if (lot.getRemaining().signum() == 0) continue;

            BigDecimal quantity = toSell.min(lot.getRemaining());
            LotSale sale = newSale(trade, quantity);
            sale.setLot(lot);

            sale.setProceeds(share(proceeds, quantity, toSell));
            sale.setCost(share(lot.getRemainingCost(), quantity, lot.getRemaining()));
            sale.setProfit(subtract(sale.getProceeds(), sale.getCost()));

            sale.setProceedsPln(share(proceedsPln, quantity, toSell));
            sale.setCostPln(share(lot.getRemainingCostPln(), quantity, lot.getRemaining()));
            sale.setProfitPln(subtract(sale.getProceedsPln(), sale.getCostPln()));
            sales.add(sale);

            //Shares are always taken from what is left, so rounding can never add up to a difference
            proceeds = subtract(proceeds, sale.getProceeds());
            proceedsPln = subtract(proceedsPln, sale.getProceedsPln());
            toSell = toSell.subtract(quantity);
            lot.setRemainingCost(subtract(lot.getRemainingCost(), sale.getCost()));
            lot.setRemainingCostPln(subtract(lot.getRemainingCostPln(), sale.getCostPln()));
            lot.setRemaining(lot.getRemaining().subtract(quantity));
        }

        //Sold more than was ever bought: the purchase is missing, so its cost and profit stay unknown
        if (toSell.signum() > 0) {
            LotSale sale = newSale(trade, toSell);
            sale.setProceeds(proceeds);
            sale.setProceedsPln(proceedsPln);
            sales.add(sale);
        }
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
        return trade.getTransactionType() == TransactionType.BUY ? LocalTime.MIN : LocalTime.MAX;
    }
}
