package com.trackit.investmentservice.service;

import com.trackit.investmentservice.fx.FxRate;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.Lot;
import com.trackit.investmentservice.model.LotSale;
import com.trackit.investmentservice.model.StockSplit;
import com.trackit.investmentservice.model.TransactionType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static com.trackit.investmentservice.model.TransactionType.BUY;
import static com.trackit.investmentservice.model.TransactionType.SELL;
import static com.trackit.investmentservice.model.TransactionType.TRANSFER_OUT;
import static org.assertj.core.api.Assertions.assertThat;

class LotCalculatorTest {

    //EUR is 4.00 PLN before 10 January and 5.00 from then on
    private static final FxRates RATES = new FxRates(List.of(
            new FxRate("EUR", LocalDate.of(2025, 12, 31), new BigDecimal("4.00")),
            new FxRate("EUR", LocalDate.of(2026, 1, 10), new BigDecimal("5.00"))),
            LocalDate.of(2026, 12, 31));

    private final Instrument instrument = new Instrument();
    private final List<StockSplit> splits = new ArrayList<>();

    @Test
    void calculate_usesOldestLotFirst_whenSelling() {
        LotCalculator.Result result = calculate("EUR",
                trade(BUY, 1, "10", "1000", "EUR"),
                trade(BUY, 2, "10", "2000", "EUR"),
                trade(SELL, 3, "15", "3000", "EUR"));

        assertThat(amounts(result.lots(), Lot::getRemaining)).containsExactly("0", "5");
        assertThat(amounts(result.lots(), Lot::getRemainingCost)).containsExactly("0", "1000");
        assertThat(amounts(result.sales(), LotSale::getQuantity)).containsExactly("10", "5");
        assertThat(amounts(result.sales(), LotSale::getCost)).containsExactly("1000", "1000");
        assertThat(amounts(result.sales(), LotSale::getProceeds)).containsExactly("2000", "1000");
        assertThat(amounts(result.sales(), LotSale::getProfit)).containsExactly("1000", "0");
    }

    //N2: files list the newest trade first, and that used to change the result
    @Test
    void calculate_givesSameResult_whateverTheRowOrder() {
        InvestmentTransaction buy = trade(BUY, 1, "10", "1000", "EUR");
        InvestmentTransaction sell = trade(SELL, 2, "5", "600", "EUR");

        LotCalculator.Result oldestFirst = calculate("EUR", buy, sell);
        LotCalculator.Result newestFirst = calculate("EUR", sell, buy);

        assertThat(amounts(oldestFirst.lots(), Lot::getRemainingCost)).containsExactly("500");
        assertThat(amounts(newestFirst.lots(), Lot::getRemainingCost)).containsExactly("500");
        assertThat(amounts(newestFirst.sales(), LotSale::getProfit)).containsExactly("100");
    }

    @Test
    void calculate_ordersTradesOfOneDayByTime() {
        InvestmentTransaction cheap = trade(BUY, 1, "1", "100", "EUR");
        cheap.setTransactionTime(LocalTime.of(15, 0));
        InvestmentTransaction expensive = trade(BUY, 1, "1", "200", "EUR");
        expensive.setTransactionTime(LocalTime.of(9, 0));
        InvestmentTransaction sell = trade(SELL, 1, "1", "250", "EUR");
        sell.setTransactionTime(LocalTime.of(12, 0));

        assertThat(amounts(calculate("EUR", cheap, sell, expensive).sales(), LotSale::getProfit)).containsExactly("50");
    }

    @Test
    void calculate_sellsWhatWasBoughtTheSameDay_whenTimesAreUnknown() {
        LotCalculator.Result result = calculate("EUR",
                trade(SELL, 1, "1", "150", "EUR"),
                trade(BUY, 1, "1", "100", "EUR"));

        assertThat(amounts(result.sales(), LotSale::getProfit)).containsExactly("50");
    }

    @Test
    void calculate_leavesProfitUnknown_whenMoreWasSoldThanBought() {
        LotCalculator.Result result = calculate("EUR",
                trade(BUY, 1, "4", "400", "EUR"),
                trade(SELL, 2, "10", "2000", "EUR"),
                trade(BUY, 3, "3", "600", "EUR"));

        assertThat(amounts(result.sales(), LotSale::getQuantity)).containsExactly("4", "6");
        assertThat(amounts(result.sales(), LotSale::getProceeds)).containsExactly("800", "1200");
        assertThat(amounts(result.sales(), LotSale::getProfit)).containsExactly("400", null);
        assertThat(result.sales().get(1).getLot()).isNull();
        //A later purchase is still held, it can't pay for an earlier sale
        assertThat(amounts(result.lots(), Lot::getRemaining)).containsExactly("0", "3");
    }

    @Test
    void calculate_neverLosesAmountsToRounding() {
        LotCalculator.Result result = calculate("EUR",
                trade(BUY, 1, "3", "100", "EUR"),
                trade(SELL, 2, "1", "40", "EUR"),
                trade(SELL, 3, "1", "40", "EUR"),
                trade(SELL, 4, "1", "40", "EUR"));

        assertThat(amounts(result.sales(), LotSale::getCost)).containsExactly("33.3333", "33.3334", "33.3333");
        assertThat(amounts(result.lots(), Lot::getRemainingCost)).containsExactly("0");
    }

    @Test
    void calculate_usesTheRateFromBeforeEachTrade_forPln() {
        LotCalculator.Result result = calculate("EUR",
                trade(BUY, 1, "1", "100", "EUR"),
                //The new rate of the 10th only counts from the 11th
                trade(BUY, 10, "1", "100", "EUR"),
                trade(SELL, 11, "1", "100", "EUR"));

        assertThat(amounts(result.lots(), Lot::getCostPln)).containsExactly("400", "400");
        //No profit in EUR, but 100 in PLN because the euro went up
        assertThat(amounts(result.sales(), LotSale::getProfit)).containsExactly("0");
        assertThat(amounts(result.sales(), LotSale::getProfitPln)).containsExactly("100");
    }

    @Test
    void calculate_convertsToTheAccountsCurrency_whenPaidInAnother() {
        LotCalculator.Result result = calculate("PLN", trade(BUY, 1, "1", "100", "EUR"));

        assertThat(result.lots().get(0).getCurrency()).isEqualTo("PLN");
        assertThat(amounts(result.lots(), Lot::getCost)).containsExactly("400");
    }

    @Test
    void calculate_leavesOnlyPlnUnknown_whenRateIsMissing() {
        LotCalculator.Result result = calculate("USD",
                trade(BUY, 1, "2", "200", "USD"),
                trade(SELL, 2, "1", "150", "USD"));

        assertThat(amounts(result.lots(), Lot::getRemainingCost)).containsExactly("100");
        assertThat(amounts(result.sales(), LotSale::getProfit)).containsExactly("50");
        assertThat(result.lots().get(0).getCostPln()).isNull();
        assertThat(result.sales().get(0).getProfitPln()).isNull();
    }

    @Test
    void calculate_multipliesSharesButNotCost_whenSplit() {
        split(5, "1", "10");

        LotCalculator.Result result = calculate("EUR",
                trade(BUY, 1, "10", "1000", "EUR"),
                trade(SELL, 3, "2", "300", "EUR"),
                trade(SELL, 6, "40", "800", "EUR"));

        //8 old shares became 80, and half of them were sold
        assertThat(amounts(result.lots(), Lot::getRemaining)).containsExactly("40");
        assertThat(amounts(result.lots(), Lot::getRemainingCost)).containsExactly("400");
        assertThat(amounts(result.sales(), LotSale::getQuantity)).containsExactly("2", "40");
        assertThat(amounts(result.sales(), LotSale::getProfit)).containsExactly("100", "400");
    }

    @Test
    void calculate_appliesSplit_whenNothingWasTradedAfterwards() {
        split(5, "1", "10");

        assertThat(amounts(calculate("EUR", trade(BUY, 1, "10", "1000", "EUR")).lots(), Lot::getRemaining))
                .containsExactly("100");
    }

    @Test
    void calculate_countsTradesOnTheSplitDay_inNewShares() {
        split(5, "1", "10");

        LotCalculator.Result result = calculate("EUR",
                trade(BUY, 4, "1", "100", "EUR"),
                trade(BUY, 5, "1", "10", "EUR"));

        assertThat(amounts(result.lots(), Lot::getRemaining)).containsExactly("10", "1");
    }

    @Test
    void calculate_appliesEverySplitInOrder_whenThereAreSeveral() {
        split(9, "3", "1");
        split(5, "2", "3");

        //10 -> 15 -> 5
        assertThat(amounts(calculate("EUR", trade(BUY, 1, "10", "1000", "EUR")).lots(), Lot::getRemaining))
                .containsExactly("5");
    }

    @Test
    void calculate_leavesNothingBehind_whenTheBrokerRoundedDifferently() {
        split(5, "3", "1");

        //Two thirds of a share, which brokers round up or down
        for (String sold : List.of("0.66666667", "0.6666")) {
            LotCalculator.Result result = calculate("EUR",
                    trade(BUY, 1, "1", "100", "EUR"),
                    trade(BUY, 2, "1", "100", "EUR"),
                    trade(SELL, 6, sold, "250", "EUR"));

            assertThat(amounts(result.lots(), Lot::getRemaining)).containsExactly("0", "0");
            assertThat(result.sales()).hasSize(2).allMatch(sale -> sale.getLot() != null);
            assertThat(amounts(result.sales(), LotSale::getProfit)).containsExactly("25", "25");
        }
    }

    @Test
    void calculate_stillReportsMissingPurchases_whenThereWasASplit() {
        split(5, "1", "10");

        LotCalculator.Result result = calculate("EUR",
                trade(BUY, 1, "1", "100", "EUR"),
                trade(SELL, 6, "12", "240", "EUR"));

        assertThat(amounts(result.sales(), LotSale::getQuantity)).containsExactly("10", "2");
        assertThat(result.sales().get(1).getLot()).isNull();
    }

    @Test
    void calculate_sellsTheLotTheBrokerNames_whenAnOlderOneIsStillHeld() {
        LotCalculator.Result result = calculate("EUR",
                position("P1", trade(BUY, 1, "10", "1000", "EUR")),
                position("P2", trade(BUY, 2, "10", "2000", "EUR")),
                position("P2", trade(SELL, 3, "4", "1000", "EUR")));

        assertThat(amounts(result.lots(), Lot::getRemaining)).containsExactly("10", "6");
        assertThat(amounts(result.sales(), LotSale::getProfit)).containsExactly("200");
    }

    @Test
    void calculate_usesEveryPurchaseOfThePosition_oldestFirst() {
        LotCalculator.Result result = calculate("EUR",
                position("P1", trade(BUY, 1, "10", "1000", "EUR")),
                position("P2", trade(BUY, 2, "1", "200", "EUR")),
                position("P2", trade(BUY, 3, "1", "300", "EUR")),
                position("P2", trade(SELL, 4, "2", "600", "EUR")));

        assertThat(amounts(result.lots(), Lot::getRemaining)).containsExactly("10", "0", "0");
        assertThat(amounts(result.sales(), LotSale::getProfit)).containsExactly("100", "0");
    }

    @Test
    void calculate_leavesOtherLotsAlone_whenTheNamedPurchaseIsUnknown() {
        LotCalculator.Result result = calculate("EUR",
                position("P1", trade(BUY, 1, "10", "1000", "EUR")),
                position("MOVED", trade(SELL, 2, "4", "1000", "EUR")));

        assertThat(amounts(result.lots(), Lot::getRemaining)).containsExactly("10");
        assertThat(result.sales()).hasSize(1);
        assertThat(result.sales().get(0).getLot()).isNull();
        assertThat(result.sales().get(0).getProfit()).isNull();
    }

    //XTB books 10.5 shares as 0.5 and 10, and can sell all of them under the ID of the first
    @Test
    void calculate_usesTheRestOfTheOrder_whenTheNamedPurchaseIsTooSmall() {
        LotCalculator.Result result = calculate("EUR",
                position("OLD", priced("90", trade(BUY, 1, "20", "1800", "EUR"))),
                position("P1", priced("100", trade(BUY, 2, "0.5", "50", "EUR"))),
                position("P2", priced("100", trade(BUY, 2, "10", "1000", "EUR"))),
                position("OTHER", priced("101", trade(BUY, 2, "20", "2020", "EUR"))),
                position("P1", priced("120", trade(SELL, 3, "0.5", "60", "EUR"))),
                position("P1", priced("120", trade(SELL, 3, "10", "1200", "EUR"))));

        assertThat(amounts(result.lots(), Lot::getRemaining)).containsExactly("20", "0", "0", "20");
        assertThat(result.sales()).allMatch(sale -> sale.getLot() != null);
        assertThat(amounts(result.sales(), LotSale::getProfit)).containsExactlyInAnyOrder("10", "200");
    }

    @Test
    void calculate_takesTheOldestSharesOutAtCost_whenTheyMoveToAnotherBroker() {
        LotCalculator.Result result = calculate("EUR",
                trade(BUY, 1, "10", "1000", "EUR"),
                trade(BUY, 2, "10", "2000", "EUR"),
                trade(TRANSFER_OUT, 11, "15", "2250", "EUR"),
                trade(SELL, 12, "5", "1500", "EUR"));

        assertThat(amounts(result.lots(), Lot::getRemaining)).containsExactly("0", "0");
        assertThat(amounts(result.sales(), LotSale::getCost)).containsExactly("1000", "1000", "1000");
        //Nothing is earned by moving them, also in PLN, where the rate has changed since
        assertThat(amounts(result.sales(), LotSale::getProfit)).containsExactly("0", "0", "500");
        assertThat(amounts(result.sales(), LotSale::getProfitPln).subList(0, 2)).containsExactly("0", "0");
    }

    private InvestmentTransaction priced(String price, InvestmentTransaction trade) {
        trade.setPrice(new BigDecimal(price));
        return trade;
    }

    private InvestmentTransaction position(String id, InvestmentTransaction trade) {
        trade.setPositionId(id);
        return trade;
    }

    private void split(int day, String before, String after) {
        StockSplit split = new StockSplit();
        split.setSplitDate(LocalDate.of(2026, 1, day));
        split.setSharesBefore(new BigDecimal(before));
        split.setSharesAfter(new BigDecimal(after));
        splits.add(split);
    }

    private LotCalculator.Result calculate(String accountCurrency, InvestmentTransaction... trades) {
        InvestmentAccount account = new InvestmentAccount();
        account.setCurrency(accountCurrency);
        return LotCalculator.calculate(account, List.of(trades), splits, RATES);
    }

    private InvestmentTransaction trade(TransactionType type, int day, String quantity, String amount, String currency) {
        InvestmentTransaction trade = new InvestmentTransaction();
        trade.setInstrument(instrument);
        trade.setTransactionType(type);
        trade.setTransactionDate(LocalDate.of(2026, 1, day));
        trade.setQuantity(new BigDecimal(quantity));
        trade.setAmount(new BigDecimal(amount));
        trade.setCurrency(currency);
        return trade;
    }

    //Plain numbers, so that 500 and 500.0000 are the same
    private <T> List<String> amounts(List<T> items, Function<T, BigDecimal> amount) {
        return items.stream()
                .map(amount)
                .map(value -> value == null ? null
                        : value.signum() == 0 ? "0" : value.stripTrailingZeros().toPlainString())
                .toList();
    }
}
