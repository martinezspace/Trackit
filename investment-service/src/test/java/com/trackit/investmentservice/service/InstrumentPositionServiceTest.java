package com.trackit.investmentservice.service;

import java.util.Arrays;
import com.trackit.investmentservice.bonds.BondRepository;
import com.trackit.investmentservice.dto.PerformanceResponseDTO;
import com.trackit.investmentservice.dto.InstrumentDayResponseDTO;
import com.trackit.investmentservice.dto.InstrumentPositionResponseDTO;
import com.trackit.investmentservice.dto.InstrumentTransactionResponseDTO;
import com.trackit.investmentservice.dto.PositionResponseDTO;
import com.trackit.investmentservice.model.StockSplit;
import com.trackit.investmentservice.model.UserInstrument;
import com.trackit.investmentservice.repository.StockSplitRepository;
import com.trackit.investmentservice.repository.UserInstrumentRepository;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.fx.FxRate;
import com.trackit.investmentservice.fx.FxRateService;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.mapper.HoldingMapper;
import com.trackit.investmentservice.model.AccountType;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.PriceHistory;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.investmentservice.repository.ImportBatchRepository;
import com.trackit.investmentservice.repository.InstrumentRepository;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.repository.PriceHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import static com.trackit.investmentservice.model.TransactionType.BUY;
import static com.trackit.investmentservice.model.TransactionType.DEPOSIT;
import static com.trackit.investmentservice.model.TransactionType.DIVIDEND;
import static com.trackit.investmentservice.model.TransactionType.SELL;
import static com.trackit.investmentservice.model.TransactionType.TAX;
import static com.trackit.investmentservice.model.TransactionType.TRANSFER_IN;
import static com.trackit.investmentservice.model.TransactionType.TRANSFER_OUT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import({InstrumentPositionService.class, PortfolioService.class, OkiTaxService.class, AccountHistoryLoader.class,
        BondRepository.class, AccountHistoryService.class, HoldingService.class, HoldingMapper.class})
class InstrumentPositionServiceTest {

    @TestConfiguration
    static class OnTenthOfJanuary {
        @Bean
        Clock clock() {
            return Clock.fixed(day(10).atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        }
    }

    @Autowired
    private InstrumentPositionService positionService;
    @Autowired
    private PortfolioService portfolioService;
    @Autowired
    private HoldingService holdingService;
    @Autowired
    private InvestmentAccountRepository accountRepository;
    @Autowired
    private ImportBatchRepository importBatchRepository;
    @Autowired
    private InstrumentRepository instrumentRepository;
    @Autowired
    private InvestmentTransactionRepository transactionRepository;
    @Autowired
    private PriceHistoryRepository priceHistoryRepository;
    @Autowired
    private StockSplitRepository stockSplitRepository;
    @Autowired
    private UserInstrumentRepository userInstrumentRepository;

    @MockitoBean
    private FxRateService fxRateService;

    private final UUID userId = UUID.randomUUID();
    private InvestmentAccount xtb;
    private Instrument share;

    @BeforeEach
    void setUp() {
        xtb = account("PLN");
        share = instrument("Share", "SHR");
        rates();
    }

    @Test
    void getPosition_splitsProfitIntoHeldSoldAndDividends() {
        money(xtb, DEPOSIT, 1, "2000");
        trade(xtb, share, BUY, 2, "10", "50", "505");
        trade(xtb, share, BUY, 3, "10", "70", "700");
        trade(xtb, share, SELL, 5, "10", "80", "800");
        payout(xtb, share, DIVIDEND, 6, "30");
        payout(xtb, share, TAX, 6, "5");
        price(share, 9, "90");

        PositionResponseDTO position = position(null, null).getPosition();

        assertThat(position).extracting(PositionResponseDTO::getQuantity, PositionResponseDTO::getValue,
                        PositionResponseDTO::getCost, PositionResponseDTO::getProfit,
                        PositionResponseDTO::getProfitPct, PositionResponseDTO::getRealisedProfit,
                        PositionResponseDTO::getDividends, PositionResponseDTO::getTotalProfit,
                        PositionResponseDTO::getAveragePrice, PositionResponseDTO::getSoldWithoutPurchase)
                .containsExactly("10", "900.00", "700.00", "200.00", "28.57", "295.00", "25.00", "520.00", "70", "0");
        //900 in shares and 1620 in cash
        assertThat(position.getSharePct()).isEqualTo("35.71");
        //Taxed as it happens, unlike the 200 on what is still held
        assertThat(position.getRealised()).isEqualTo("320.00");
    }

    @Test
    void getPosition_saysWhatEachSaleEarned() {
        money(xtb, DEPOSIT, 1, "2000");
        trade(xtb, share, BUY, 2, "10", "50", "505");
        trade(xtb, share, BUY, 3, "10", "70", "700");
        trade(xtb, share, SELL, 5, "15", "80", "1200");
        price(share, 9, "90");

        //The oldest purchase first: 1200 for the 505 and half of the 700
        assertThat(position(null, null).getTransactions())
                .extracting(InstrumentTransactionResponseDTO::getType, InstrumentTransactionResponseDTO::getSaleProfit)
                .containsExactly(tuple("SELL", "345.00"), tuple("BUY", null), tuple("BUY", null));
    }

    @Test
    void getPosition_estimatesBelkaTax_onlyOnAccountsTaxedEachYear() {
        InvestmentAccount ike = account("PLN");
        ike.setAccountType(AccountType.IKE);
        money(xtb, DEPOSIT, 1, "2000");
        trade(xtb, share, BUY, 2, "10", "50", "500");
        trade(xtb, share, SELL, 5, "5", "80", "400");
        //100 before the 15 taken abroad, which counts towards the 19
        transaction(xtb, share, DIVIDEND, 6, "85").setTax(new BigDecimal("15"));
        money(ike, DEPOSIT, 1, "1000");
        trade(ike, share, BUY, 2, "10", "50", "500");
        trade(ike, share, SELL, 5, "10", "80", "800");
        price(share, 9, "90");

        PositionResponseDTO result = position(null, null).getPosition();

        //19% of the 150 from the sale, and 4 more on the dividend
        assertThat(result.getTaxThisYear()).isEqualTo("32.50");
        //19% of the 200 the 5 shares left have earned
        assertThat(result.getTaxIfSold()).isEqualTo("38.00");
    }

    @Test
    void getPosition_earnedTheSameAsInThePortfolio() {
        money(xtb, DEPOSIT, 1, "2000");
        trade(xtb, share, BUY, 2, "10", "50", "505");
        trade(xtb, share, BUY, 3, "10", "70", "700");
        trade(xtb, share, SELL, 5, "10", "80", "800");
        payout(xtb, share, DIVIDEND, 6, "30");
        price(share, 9, "90");

        for (LocalDate from : Arrays.asList(null, day(4), day(6))) {
            PerformanceResponseDTO here = position(from, null).getPerformance();
            PerformanceResponseDTO inPortfolio = portfolioService.getPortfolio(userId, List.of(), from, null, null, "PLN")
                    .getAccounts().getFirst().getHoldings().getFirst().getPerformance();

            assertThat(here).usingRecursiveComparison().isEqualTo(inPortfolio);
        }
        //Each day on what was in it then: -1%, +16.7%, +14.3%, +3.75% from the dividend and +12.5%
        assertThat(position(null, null).getPerformance().getReturnPct()).isEqualTo("54.08");
        assertThat(position(null, null).getPerformance().getPriceReturnPct()).isEqualTo("48.51");
    }

    @Test
    void getPosition_showsTheAveragePriceOfWhatWasHeldThatDay() {
        trade(xtb, share, BUY, 2, "10", "50", "500");
        trade(xtb, share, BUY, 4, "10", "70", "700");
        trade(xtb, share, SELL, 6, "10", "80", "800");
        trade(xtb, share, SELL, 8, "10", "80", "800");

        InstrumentPositionResponseDTO result = position(null, null);

        assertThat(result.getDays()).extracting(InstrumentDayResponseDTO::getDate,
                        InstrumentDayResponseDTO::getPrice, InstrumentDayResponseDTO::getAveragePrice)
                .containsExactly(
                        tuple("2026-01-02", "50", "50"), tuple("2026-01-03", "50", "50"),
                        tuple("2026-01-04", "70", "60"), tuple("2026-01-05", "70", "60"),
                        tuple("2026-01-06", "80", "70"), tuple("2026-01-07", "80", "70"),
                        tuple("2026-01-08", "80", null), tuple("2026-01-09", "80", null),
                        tuple("2026-01-10", "80", null));
        assertThat(result.getPosition().getQuantity()).isEqualTo("0");
        assertThat(result.getPosition().getAveragePrice()).isNull();
        assertThat(result.getHeldByAccountIds()).isEmpty();
    }

    @Test
    void getPosition_showsPricesFromBeforeThePurchase() {
        price(share, 2, "40");
        trade(xtb, share, BUY, 8, "10", "50", "500");
        price(share, 9, "60");

        for (InstrumentPositionResponseDTO result : List.of(position(null, null), position(day(2), null))) {
            assertThat(result.getDays().getFirst()).extracting(InstrumentDayResponseDTO::getDate,
                    InstrumentDayResponseDTO::getPrice, InstrumentDayResponseDTO::getAveragePrice)
                    .containsExactly("2026-01-02", "40", null);
            //The price rose by half, but the user was there for less of it
            assertThat(result.getPriceChangePct()).isEqualTo("50.00");
            assertThat(result.getPerformance().getReturnPct()).isEqualTo("20.00");
        }
    }

    @Test
    void getPosition_usesThePeriodOnlyForPrices() {
        trade(xtb, share, BUY, 2, "10", "50", "500");
        price(share, 4, "60");
        price(share, 7, "75");
        price(share, 9, "90");

        InstrumentPositionResponseDTO result = position(day(4), day(7));

        assertThat(result.getDays()).hasSize(4);
        assertThat(result.getPrice()).isEqualTo("75");
        assertThat(result.getPriceChangePct()).isEqualTo("25.00");
        assertThat(result.getPosition().getValue()).isEqualTo("900.00");
        //What the user has is today's, whatever the period
        assertThat(result.getPosition().getPrice()).isEqualTo("90");
        assertThat(result.getTransactions()).hasSize(1);
    }

    @Test
    void getPosition_countsOlderTradesInTodaysShares_whenThereWasASplit() {
        trade(xtb, share, BUY, 2, "10", "100", "1000");
        trade(xtb, share, SELL, 3, "5", "100", "500");
        split(share, 5);
        price(share, 9, "15");

        InstrumentPositionResponseDTO result = position(null, null);

        assertThat(result.getDays().getFirst().getPrice()).isEqualTo("10");
        assertThat(result.getDays()).extracting(InstrumentDayResponseDTO::getAveragePrice).containsOnly("10");
        assertThat(result.getPosition().getQuantity()).isEqualTo("50");
        //The transaction itself stays as it was that day
        InstrumentTransactionResponseDTO purchase = result.getTransactions().getLast();
        assertThat(purchase.getQuantity()).isEqualTo("10");
        assertThat(purchase.getPrice()).isEqualTo("100");
        assertThat(purchase.getPriceChangePct()).isEqualTo("50.00");
    }

    @Test
    void getPosition_addsAccountsTogether() {
        rates(rate("EUR", 1, "4.00"));
        InvestmentAccount trading212 = account("EUR");
        trade(xtb, share, BUY, 2, "10", "50", "500");
        trade(trading212, share, BUY, 3, "5", "80", "100");
        price(share, 9, "90");

        InstrumentPositionResponseDTO both = position(null, null);

        assertThat(both.getPosition().getValue()).isEqualTo("1350.00");
        assertThat(both.getPosition().getCost()).isEqualTo("900.00");
        assertThat(both.getPosition().getAveragePrice()).isEqualTo("60");
        assertThat(both.getTransactions()).extracting(InstrumentTransactionResponseDTO::getAccountId,
                        InstrumentTransactionResponseDTO::getAmount, InstrumentTransactionResponseDTO::getCurrency,
                        InstrumentTransactionResponseDTO::getConvertedAmount, InstrumentTransactionResponseDTO::getExchangeRate)
                .containsExactly(
                        tuple(trading212.getId().toString(), "100.00", "EUR", "400.00", "4"),
                        tuple(xtb.getId().toString(), "500.00", "PLN", "500.00", null));
    }

    @Test
    void getPosition_leavesOutWhatAClosedAccountStillHeld() {
        InvestmentAccount closed = account("PLN");
        trade(closed, share, BUY, 2, "10", "50", "500");
        trade(xtb, share, BUY, 3, "10", "70", "700");
        price(share, 2, "80");
        price(share, 9, "90");
        closed.setClosedAt(day(5).atTime(12, 0).toInstant(ZoneOffset.UTC));
        accountRepository.saveAndFlush(closed);

        InstrumentPositionResponseDTO result = position(null, null);

        assertThat(result.getPosition()).extracting(PositionResponseDTO::getQuantity, PositionResponseDTO::getValue,
                        PositionResponseDTO::getCost, PositionResponseDTO::getProfit, PositionResponseDTO::getAveragePrice)
                .containsExactly("10", "900.00", "700.00", "200.00", "70");
        assertThat(result.getPosition().getTaxIfSold()).isEqualTo("38.00");
        //Until it was closed, its shares counted too
        assertThat(result.getDays()).filteredOn(each -> List.of("2026-01-05", "2026-01-06").contains(each.getDate()))
                .extracting(InstrumentDayResponseDTO::getAveragePrice).containsExactly("60", "70");
    }

    @Test
    void getPosition_keepsWhatWasPaid_whenSharesMovedToAnotherBroker() {
        rates(rate("EUR", 1, "4.00"), rate("EUR", 3, "5.00"));
        InvestmentAccount old = account("PLN");
        trade(old, share, BUY, 2, "10", "50", "500");
        trade(old, share, TRANSFER_OUT, 4, "10", "50", "500");
        trade(xtb, share, TRANSFER_IN, 6, "10", "50", "500");
        price(share, 2, "50");
        price(share, 9, "90");

        InstrumentPositionResponseDTO result = position(null, null);

        assertThat(result.getPosition()).extracting(PositionResponseDTO::getQuantity, PositionResponseDTO::getCost,
                        PositionResponseDTO::getProfit, PositionResponseDTO::getRealisedProfit,
                        PositionResponseDTO::getTotalProfit, PositionResponseDTO::getAveragePrice)
                .containsExactly("10", "500.00", "400.00", "0.00", "400.00", "50");
        //Moving them isn't a sale
        assertThat(result.getTransactions()).extracting(InstrumentTransactionResponseDTO::getType,
                        InstrumentTransactionResponseDTO::getSaleProfit)
                .containsExactly(tuple("TRANSFER_IN", null), tuple("TRANSFER_OUT", null), tuple("BUY", null));
        assertThat(result.getDays()).extracting(InstrumentDayResponseDTO::getAveragePrice).containsOnly("50");
        //Nor in another currency, where the rate has changed since
        assertThat(positionService.getPosition(userId, share.getId(), List.of(), null, null, "EUR")
                .getPosition().getRealisedProfit()).isEqualTo("0.00");
    }

    @Test
    void getPosition_saysWhoHoldsIt_whenTheChosenAccountDoesNot() {
        InvestmentAccount other = account("PLN");
        trade(xtb, share, BUY, 2, "10", "50", "500");

        recalculate();
        InstrumentPositionResponseDTO result =
                positionService.getPosition(userId, share.getId(), List.of(other.getId()), null, null, "PLN");

        assertThat(result.getTransactions()).isEmpty();
        assertThat(result.getDays()).isEmpty();
        assertThat(result.getPosition().getQuantity()).isEqualTo("0");
        assertThat(result.getHeldByAccountIds()).containsExactly(xtb.getId().toString());
    }

    @Test
    void getPosition_leavesProfitUnknown_whenUnknownSharesWereSold() {
        trade(xtb, share, BUY, 2, "2", "50", "100");
        trade(xtb, share, SELL, 5, "10", "60", "600");

        PositionResponseDTO position = position(null, null).getPosition();

        assertThat(position.getSoldWithoutPurchase()).isEqualTo("8");
        assertThat(position.getRealisedProfit()).isNull();
        assertThat(position.getTotalProfit()).isNull();
        assertThat(position.getValue()).isEqualTo("0.00");
    }

    @Test
    void getPosition_leavesPricesUnknown_whenThereAreNone() {
        InvestmentTransaction purchase = trade(xtb, share, BUY, 2, "2", "50", "100");
        purchase.setPrice(null);
        purchase.setPriceCurrency(null);

        InstrumentPositionResponseDTO result = position(null, null);

        assertThat(result.getPrice()).isNull();
        assertThat(result.getDays()).isEmpty();
        assertThat(result.getPosition().getValue()).isNull();
        assertThat(result.getPosition().getAveragePrice()).isNull();
        assertThat(result.getPosition().getCost()).isEqualTo("100.00");
    }

    @Test
    void getPosition_usesWhatTheUserSaidItIs() {
        trade(xtb, share, BUY, 2, "10", "50", "500");
        assertThat(position(null, null).isConfirmed()).isFalse();

        UserInstrument choice = new UserInstrument();
        choice.setUserId(userId);
        choice.setInstrument(share);
        choice.setType(InstrumentType.ETF);
        userInstrumentRepository.save(choice);

        InstrumentPositionResponseDTO result = position(null, null);
        assertThat(result.getType()).isEqualTo("ETF");
        assertThat(result.isConfirmed()).isTrue();
    }

    @Test
    void getPosition_convertsCostAndTransactions_whenTheMainCurrencyIsEuro() {
        rates(rate("EUR", 1, "4.00"));
        InvestmentAccount trading212 = account("EUR");
        trade(xtb, share, BUY, 2, "10", "50", "500");
        trade(trading212, share, BUY, 3, "5", "80", "100");
        price(share, 9, "90");
        recalculate();

        InstrumentPositionResponseDTO result =
                positionService.getPosition(userId, share.getId(), List.of(), null, null, "EUR");

        assertThat(result.getPosition().getValue()).isEqualTo("337.50");
        assertThat(result.getPosition().getCost()).isEqualTo("225.00");
        //Prices stay in what the share trades in
        assertThat(result.getPosition().getAveragePrice()).isEqualTo("60");
        assertThat(result.getTransactions()).extracting(InstrumentTransactionResponseDTO::getCurrency,
                        InstrumentTransactionResponseDTO::getConvertedAmount, InstrumentTransactionResponseDTO::getExchangeRate)
                .containsExactly(tuple("EUR", "100.00", null), tuple("PLN", "125.00", "0.25"));
    }

    @Test
    void getPosition_throwsException_whenTheUserNeverTradedIt() {
        assertThatThrownBy(() -> position(null, null)).isInstanceOf(ResourceNotFoundException.class);
    }

    private InstrumentPositionResponseDTO position(LocalDate from, LocalDate to) {
        recalculate();
        return positionService.getPosition(userId, share.getId(), List.of(), from, to, "PLN");
    }

    private void recalculate() {
        accountRepository.findByUserId(userId).forEach(account -> holdingService.recalculateHoldings(account.getId()));
    }

    private void split(Instrument instrument, int day) {
        StockSplit split = new StockSplit();
        split.setInstrument(instrument);
        split.setSplitDate(day(day));
        split.setSharesBefore(BigDecimal.ONE);
        split.setSharesAfter(BigDecimal.TEN);
        stockSplitRepository.save(split);
    }

    private static LocalDate day(int day) {
        return LocalDate.of(2026, 1, day);
    }

    private void rates(FxRate... rates) {
        when(fxRateService.load(any())).thenReturn(new FxRates(List.of(rates), day(31)));
    }

    private static FxRate rate(String currency, int day, String plnRate) {
        return new FxRate(currency, day(day), new BigDecimal(plnRate));
    }

    private InvestmentAccount account(String currency) {
        InvestmentAccount account = new InvestmentAccount();
        account.setUserId(userId);
        account.setAccountType(AccountType.BROKERAGE);
        account.setBrokerName("XTB");
        account.setCurrency(currency);
        return accountRepository.saveAndFlush(account);
    }

    private Instrument instrument(String name, String ticker) {
        Instrument instrument = new Instrument();
        instrument.setName(name);
        instrument.setInstrumentType(InstrumentType.STOCK);
        instrument.addListing(ticker, null, "PLN");
        return instrumentRepository.save(instrument);
    }

    private void money(InvestmentAccount account, TransactionType type, int day, String amount) {
        transaction(account, null, type, day, amount);
    }

    private void payout(InvestmentAccount account, Instrument instrument, TransactionType type, int day, String amount) {
        transaction(account, instrument, type, day, amount);
    }

    private InvestmentTransaction trade(InvestmentAccount account, Instrument instrument, TransactionType type, int day,
                                        String quantity, String price, String amount) {
        InvestmentTransaction trade = transaction(account, instrument, type, day, amount);
        trade.setQuantity(new BigDecimal(quantity));
        trade.setPrice(new BigDecimal(price));
        trade.setPriceCurrency("PLN");
        return trade;
    }

    private InvestmentTransaction transaction(InvestmentAccount account, Instrument instrument, TransactionType type,
                                              int day, String amount) {
        InvestmentTransaction transaction = new InvestmentTransaction();
        transaction.setAccount(account);
        transaction.setInstrument(instrument);
        transaction.setTransactionType(type);
        transaction.setTransactionDate(day(day));
        transaction.setAmount(new BigDecimal(amount));
        transaction.setCurrency(account.getCurrency());
        return transactionRepository.save(transaction);
    }

    private void price(Instrument instrument, int day, String amount) {
        PriceHistory price = new PriceHistory();
        price.setListing(instrument.getPrimaryListing());
        price.setPriceDate(day(day));
        price.setClosePrice(new BigDecimal(amount));
        price.setCurrency("PLN");
        priceHistoryRepository.save(price);
    }
}
