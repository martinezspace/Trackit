package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.PerformanceResponseDTO;
import com.trackit.investmentservice.dto.PortfolioAccountResponseDTO;
import com.trackit.investmentservice.dto.PortfolioDayResponseDTO;
import com.trackit.investmentservice.dto.PortfolioHoldingResponseDTO;
import com.trackit.investmentservice.dto.PortfolioKindResponseDTO;
import com.trackit.investmentservice.dto.PortfolioResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.fx.FxRate;
import com.trackit.investmentservice.fx.FxRateService;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.mapper.HoldingMapper;
import com.trackit.investmentservice.model.AccountType;
import com.trackit.investmentservice.model.BrokerFormat;
import com.trackit.investmentservice.model.ImportBatch;
import com.trackit.investmentservice.model.ImportStatus;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.PriceHistory;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.investmentservice.model.UserInstrument;
import com.trackit.investmentservice.repository.ImportBatchRepository;
import com.trackit.investmentservice.repository.InstrumentRepository;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.repository.PriceHistoryRepository;
import com.trackit.investmentservice.repository.UserInstrumentRepository;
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
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static com.trackit.investmentservice.model.TransactionType.WITHDRAWAL;
import static com.trackit.investmentservice.model.TransactionType.CONVERSION_IN;
import static com.trackit.investmentservice.model.TransactionType.CONVERSION_OUT;
import static com.trackit.investmentservice.model.TransactionType.TRANSFER_IN;
import static com.trackit.investmentservice.model.TransactionType.TRANSFER_OUT;
import static com.trackit.investmentservice.model.TransactionType.BUY;
import static com.trackit.investmentservice.model.TransactionType.DEPOSIT;
import static com.trackit.investmentservice.model.TransactionType.DIVIDEND;
import static com.trackit.investmentservice.model.TransactionType.SELL;
import static com.trackit.investmentservice.model.TransactionType.TAX;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import({PortfolioService.class, OkiTaxService.class, AccountHistoryLoader.class, AccountHistoryService.class,
        HoldingService.class, HoldingMapper.class})
class PortfolioServiceTest {

    @TestConfiguration
    static class OnTenthOfJanuary {
        @Bean
        Clock clock() {
            return Clock.fixed(day(10).atTime(12, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        }
    }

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
    void getPortfolio_countsEverythingSinceTheFirstDeposit_whenNoDatesAreGiven() {
        money(xtb, DEPOSIT, 2, "1000");
        trade(xtb, share, BUY, 3, "10", "600");
        price(share, 3, "60");
        price(share, 9, "66");

        PortfolioResponseDTO result = portfolio(null, null);

        assertThat(result.getFrom()).isEqualTo("2026-01-01");
        assertThat(result.getTo()).isEqualTo("2026-01-10");
        assertThat(result.getPerformance()).extracting(PerformanceResponseDTO::getValue,
                        PerformanceResponseDTO::getPutIn, PerformanceResponseDTO::getEarned,
                        PerformanceResponseDTO::getReturnPct)
                .containsExactly("1060.00", "1000.00", "60.00", "6.00");
        //60 earned out of the 1000 put in
        assertThat(result.getPerformance().getPutInReturnPct()).isEqualTo("6.00");
        assertThat(result.getDays()).hasSize(9);
        assertThat(result.getDays().getFirst().getDate()).isEqualTo("2026-01-02");
        assertThat(result.getDays().getFirst().getWithoutEarnings()).isEqualTo("1000.00");
    }

    @Test
    void getPortfolio_comparesWithTheEndOfTheFirstDay() {
        money(xtb, DEPOSIT, 2, "1000");
        trade(xtb, share, BUY, 3, "10", "600");
        price(share, 3, "60");
        price(share, 5, "70");
        money(xtb, DEPOSIT, 5, "200");
        money(xtb, DEPOSIT, 7, "100");
        price(share, 9, "77");

        PortfolioResponseDTO result = portfolio(day(5), day(9));

        assertThat(result.getPerformance().getValue()).isEqualTo("1470.00");
        assertThat(result.getPerformance().getPutIn()).isEqualTo("100.00");
        assertThat(result.getPerformance().getEarned()).isEqualTo("70.00");
        assertThat(result.getDays()).extracting(PortfolioDayResponseDTO::getWithoutEarnings)
                .containsExactly("1300.00", "1300.00", "1400.00", "1400.00", "1400.00");
    }

    @Test
    void getPortfolio_addsAccountsInPln() {
        rates(rate("EUR", 1, "4.00"), rate("EUR", 8, "4.50"));
        InvestmentAccount trading212 = account("EUR");
        money(xtb, DEPOSIT, 2, "1000");
        money(trading212, DEPOSIT, 4, "100");

        PortfolioResponseDTO result = portfolio(null, null);

        assertThat(result.getAccounts()).extracting(each -> each.getPerformance().getValue())
                .containsExactly("1000.00", "450.00");
        assertThat(result.getPerformance().getValue()).isEqualTo("1450.00");
        assertThat(result.getPerformance().getPutIn()).isEqualTo("1400.00");
        //The euro got more expensive
        assertThat(result.getPerformance().getEarned()).isEqualTo("50.00");
    }

    @Test
    void getPortfolio_addsAccountsInTheMainCurrency_whenItIsEuro() {
        rates(rate("EUR", 1, "4.00"), rate("EUR", 8, "4.50"));
        InvestmentAccount trading212 = account("EUR");
        money(xtb, DEPOSIT, 2, "1000");
        money(trading212, DEPOSIT, 4, "100");

        PortfolioResponseDTO result = portfolioService.getPortfolio(userId, List.of(), null, null, null, "EUR");

        assertThat(result.getCurrency()).isEqualTo("EUR");
        assertThat(result.getAccounts()).extracting(each -> each.getPerformance().getValue())
                .containsExactly("222.22", "100.00");
        assertThat(result.getPerformance().getPutIn()).isEqualTo("350.00");
        //The złoty got cheaper
        assertThat(result.getPerformance().getEarned()).isEqualTo("-27.78");
        //Yearly limits are in PLN by law
        assertThat(result.getAccounts().getFirst().getPaidInThisYear()).isEqualTo("1000.00");
    }

    @Test
    void getPortfolio_countsOnlyChosenAccounts() {
        InvestmentAccount other = account("PLN");
        money(xtb, DEPOSIT, 2, "1000");
        money(other, DEPOSIT, 2, "70");

        assertThat(portfolioService.getPortfolio(userId, List.of(other.getId()), null, null, null, "PLN").getPerformance().getValue())
                .isEqualTo("70.00");
    }

    @Test
    void getPortfolio_showsWhatEachInstrumentEarned() {
        Instrument sold = instrument("Already sold", "OLD");
        money(xtb, DEPOSIT, 1, "5000");
        trade(xtb, share, BUY, 2, "10", "1000");
        price(share, 2, "100");
        trade(xtb, sold, BUY, 3, "5", "500");
        trade(xtb, sold, SELL, 6, "5", "450");
        payout(xtb, share, DIVIDEND, 7, "30");
        payout(xtb, share, TAX, 7, "5");
        price(share, 9, "110");

        PortfolioResponseDTO result = portfolio(day(2), null);
        PortfolioAccountResponseDTO account = result.getAccounts().getFirst();

        assertThat(account.getHoldings()).extracting(PortfolioHoldingResponseDTO::getName,
                        PortfolioHoldingResponseDTO::getQuantity,
                        holding -> holding.getPerformance().getValue(),
                        holding -> holding.getPerformance().getEarned(),
                        holding -> holding.getPerformance().getReturnPct(),
                        holding -> holding.getPerformance().getPriceReturnPct(),
                        holding -> holding.getPerformance().getDividends(),
                        holding -> holding.getPerformance().getTaxes())
                //What was sold is only in the list of transactions. 2.5% from the dividend, then 10% from the price.
                .containsExactly(tuple("Share", "10", "1100.00", "125.00", "12.75", "10.00", "25.00", "5.00"));
        assertThat(account.getCash()).isEqualTo("3975.00");
        //Together with the 50 lost on the one that was sold
        assertThat(account.getPerformance().getEarned()).isEqualTo("75.00");
        assertThat(result.getPerformance().getDividends()).isEqualTo("25.00");
    }

    @Test
    void getPortfolio_saysWhereThePriceIsFrom() {
        money(xtb, DEPOSIT, 1, "1000");
        trade(xtb, share, BUY, 2, "10", "600").setPrice(new BigDecimal("60"));

        PortfolioHoldingResponseDTO holding = portfolio(null, null).getAccounts().getFirst().getHoldings().getFirst();

        assertThat(holding.getPrice()).isEqualTo("60");
        assertThat(holding.getPriceDate()).isEqualTo("2026-01-02");
        assertThat(holding.getPriceSource()).isEqualTo("TRADE");
    }

    @Test
    void getPortfolio_saysWhatTheSharesStillHeldCost() {
        money(xtb, DEPOSIT, 1, "2000");
        trade(xtb, share, BUY, 2, "10", "500").setPrice(new BigDecimal("50"));
        trade(xtb, share, BUY, 3, "10", "700").setPrice(new BigDecimal("70"));
        trade(xtb, share, SELL, 5, "10", "800").setPrice(new BigDecimal("80"));
        price(share, 9, "90");

        PortfolioHoldingResponseDTO holding = portfolio(null, null).getAccounts().getFirst().getHoldings().getFirst();

        //The cheaper ones were sold first
        assertThat(holding.getAveragePrice()).isEqualTo("70");
        assertThat(holding.getPrice()).isEqualTo("90");
        //As a broker shows it: 900 for what cost 700, without the 300 from the sale
        assertThat(holding.getHeldProfit()).isEqualTo("200.00");
        assertThat(holding.getHeldReturnPct()).isEqualTo("28.57");
        assertThat(holding.getPerformance().getEarned()).isEqualTo("500.00");
    }

    @Test
    void getPortfolio_countsWhatWasHeldAtTheEndOfThePeriod_whenSomeWasSoldLater() {
        money(xtb, DEPOSIT, 1, "2000");
        trade(xtb, share, BUY, 2, "10", "500").setPrice(new BigDecimal("50"));
        trade(xtb, share, BUY, 3, "10", "700").setPrice(new BigDecimal("70"));
        trade(xtb, share, SELL, 5, "10", "800").setPrice(new BigDecimal("80"));

        PortfolioHoldingResponseDTO holding = portfolio(null, day(4)).getAccounts().getFirst().getHoldings().getFirst();

        //Both purchases, 20 shares worth 70 each
        assertThat(holding.getHeldProfit()).isEqualTo("200.00");
        assertThat(holding.getHeldReturnPct()).isEqualTo("16.67");
    }

    @Test
    void getPortfolio_leavesTheHeldReturnUnknown_whenAPriceIsMissing() {
        money(xtb, DEPOSIT, 1, "2000");
        trade(xtb, share, BUY, 2, "10", "500");

        PortfolioHoldingResponseDTO holding = portfolio(null, null).getAccounts().getFirst().getHoldings().getFirst();

        assertThat(holding.getHeldProfit()).isNull();
        assertThat(holding.getHeldReturnPct()).isNull();
    }

    @Test
    void getPortfolio_addsUpWhatIsHeldByKind_asTheUserCallsIt_withCashApart() {
        Instrument fund = instrument("Fund", "FND");
        Instrument sold = instrument("Sold", "SLD");
        UserInstrument choice = new UserInstrument();
        choice.setUserId(userId);
        choice.setInstrument(fund);
        choice.setType(InstrumentType.ETF);
        userInstrumentRepository.save(choice);
        money(xtb, DEPOSIT, 1, "3000");
        trade(xtb, share, BUY, 2, "10", "600");
        trade(xtb, fund, BUY, 2, "10", "1000");
        trade(xtb, sold, BUY, 2, "1", "100");
        trade(xtb, sold, SELL, 5, "1", "120");
        price(share, 2, "60");
        price(share, 9, "66");
        price(fund, 2, "100");
        price(fund, 9, "90");
        price(sold, 2, "100");

        PortfolioResponseDTO result = portfolio(null, null);

        //What was sold isn't held, so it's no kind
        assertThat(result.getKinds()).extracting(PortfolioKindResponseDTO::getInstrumentType,
                        kind -> kind.getPerformance().getValue(), kind -> kind.getPerformance().getEarned())
                .containsExactly(tuple("STOCK", "660.00", "60.00"), tuple("ETF", "900.00", "-100.00"));
        assertThat(result.getCash()).isEqualTo("1420.00");
    }

    @Test
    void getPortfolio_showsOnlyOneKind_withoutCash_andOnlyTheAccountsHoldingIt() {
        Instrument fund = instrument("Fund", "FND");
        UserInstrument choice = new UserInstrument();
        choice.setUserId(userId);
        choice.setInstrument(fund);
        choice.setType(InstrumentType.ETF);
        userInstrumentRepository.save(choice);
        InvestmentAccount other = account("PLN");
        money(other, DEPOSIT, 1, "500");
        money(xtb, DEPOSIT, 1, "3000");
        trade(xtb, share, BUY, 2, "10", "600");
        trade(xtb, fund, BUY, 2, "10", "1000");
        price(share, 2, "60");
        price(fund, 2, "100");
        price(fund, 9, "90");

        PortfolioResponseDTO result = portfolio(null, null, InstrumentType.ETF);

        assertThat(result.getPerformance()).extracting(PerformanceResponseDTO::getValue,
                        PerformanceResponseDTO::getPutIn, PerformanceResponseDTO::getEarned)
                .containsExactly("900.00", "1000.00", "-100.00");
        assertThat(result.getCash()).isEqualTo("0.00");
        assertThat(result.getAccounts()).singleElement().satisfies(account -> {
            assertThat(account.getAccountId()).isEqualTo(xtb.getId().toString());
            assertThat(account.getCash()).isEqualTo("0.00");
            assertThat(account.getPerformance().getValue()).isEqualTo("900.00");
            assertThat(account.getHoldings()).extracting(PortfolioHoldingResponseDTO::getName).containsExactly("Fund");
        });
        //The line of what was paid for it, under its value
        assertThat(result.getDays().getLast()).extracting(PortfolioDayResponseDTO::getValue,
                PortfolioDayResponseDTO::getWithoutEarnings).containsExactly("900.00", "1000.00");
        //The other kinds can still be chosen
        assertThat(result.getKinds()).extracting(PortfolioKindResponseDTO::getInstrumentType)
                .containsExactly("STOCK", "ETF");
    }

    @Test
    void getPortfolio_countsAClosedAccountUntilItWasClosed_asIfWhatWasLeftWasTakenOut() {
        InvestmentAccount closed = account("PLN");
        money(xtb, DEPOSIT, 1, "1000");
        money(closed, DEPOSIT, 1, "500");
        trade(closed, share, BUY, 2, "5", "300");
        price(share, 2, "60");
        price(share, 4, "70");
        closed.setClosedAt(day(5).atStartOfDay(ZoneId.of("Europe/Warsaw")).plusHours(12).toInstant());
        accountRepository.saveAndFlush(closed);

        PortfolioResponseDTO all = portfolio(null, null);
        PortfolioResponseDTO afterwards = portfolio(day(6), null);

        //Its 50 earned still count, and nothing is lost when it stops counting
        assertThat(all.getPerformance()).extracting(PerformanceResponseDTO::getValue,
                        PerformanceResponseDTO::getEarned)
                .containsExactly("1000.00", "50.00");
        assertThat(all.getDays()).filteredOn(each -> each.getDate().equals(day(5).toString()))
                .extracting(PortfolioDayResponseDTO::getValue).containsExactly("1550.00");
        assertThat(all.getAccounts()).extracting(PortfolioAccountResponseDTO::getAccountId)
                .containsExactly(xtb.getId().toString(), closed.getId().toString());
        assertThat(afterwards.getAccounts()).extracting(PortfolioAccountResponseDTO::getAccountId)
                .containsExactly(xtb.getId().toString());
        assertThat(afterwards.getPerformance().getEarned()).isEqualTo("0.00");
    }

    @Test
    void getPortfolio_leavesValueUnknown_whenAPriceIsMissing() {
        money(xtb, DEPOSIT, 1, "1000");
        trade(xtb, share, BUY, 2, "10", "600");

        PortfolioResponseDTO result = portfolio(null, null);

        assertThat(result.getPerformance().getValue()).isNull();
        assertThat(result.getPerformance().getEarned()).isNull();
        assertThat(result.getPerformance().getPutIn()).isEqualTo("1000.00");
        assertThat(result.getAccounts().getFirst().isMissingOlderTransactions()).isFalse();
    }

    @Test
    void getPortfolio_saysWhichAccountMissesOlderTransactions() {
        InvestmentAccount complete = account("PLN");
        money(complete, DEPOSIT, 1, "100");
        trade(xtb, share, BUY, 2, "10", "600");
        price(share, 2, "60");

        PortfolioResponseDTO result = portfolio(null, null);

        assertThat(result.getPerformance().getValue()).isNull();
        assertThat(result.getAccounts()).extracting(PortfolioAccountResponseDTO::isMissingOlderTransactions)
                .containsExactly(true, false);
        //What it holds is still known
        assertThat(result.getAccounts().getFirst().getHoldings().getFirst().getPerformance().getValue())
                .isEqualTo("600.00");
    }

    @Test
    void getPortfolio_leavesEarningsUnknown_whenUnknownSharesWereSold() {
        money(xtb, DEPOSIT, 1, "1000");
        trade(xtb, share, SELL, 5, "10", "600").setPrice(new BigDecimal("60"));

        PortfolioResponseDTO result = portfolio(null, null);

        assertThat(result.getPerformance().getValue()).isEqualTo("1600.00");
        assertThat(result.getPerformance().getEarned()).isNull();
        assertThat(result.getAccounts().getFirst().isMissingOlderTransactions()).isTrue();
        //Nobody knows what was paid for them
        assertThat(result.getDays()).extracting(PortfolioDayResponseDTO::getWithoutEarnings).containsOnlyNulls();
    }

    @Test
    void getPortfolio_countsSharesFromAnotherBrokerAsPutIn_atWhatTheyWereWorthThatDay() {
        trade(xtb, share, TRANSFER_IN, 3, "10", "600").setPrice(new BigDecimal("60"));
        price(share, 3, "90");
        trade(xtb, share, SELL, 5, "10", "1000");

        PortfolioResponseDTO result = portfolio(null, null);

        assertThat(result.getPerformance()).extracting(PerformanceResponseDTO::getValue, PerformanceResponseDTO::getPutIn,
                PerformanceResponseDTO::getEarned).containsExactly("1000.00", "900.00", "100.00");
        //What they gained before they came isn't known to have happened in any period here
        assertThat(result.getDays()).extracting(PortfolioDayResponseDTO::getWithoutEarnings).containsOnly("900.00");
        //The price they were taken over at isn't what they were worth that day
        assertThat(result.getDays().getFirst().getValue()).isEqualTo("900.00");
        assertThat(result.getAccounts().getFirst().isMissingOlderTransactions()).isFalse();
    }

    @Test
    void getPortfolio_countsMovedSharesOnce_alsoWhileTheyAreOnTheWay() {
        InvestmentAccount old = account("PLN");
        money(old, DEPOSIT, 1, "1000");
        trade(old, share, BUY, 1, "10", "1000");
        price(share, 1, "100");
        price(share, 3, "150");
        price(share, 5, "160");
        //Files give what was once paid, not what they were worth
        trade(old, share, TRANSFER_OUT, 3, "10", "1000").setPrice(new BigDecimal("100"));
        trade(xtb, share, TRANSFER_IN, 5, "10", "1000").setPrice(new BigDecimal("100"));
        price(share, 9, "200");

        PortfolioResponseDTO both = portfolio(null, null);

        assertThat(both.getPerformance()).extracting(PerformanceResponseDTO::getValue, PerformanceResponseDTO::getPutIn,
                        PerformanceResponseDTO::getEarned, PerformanceResponseDTO::getPutInReturnPct,
                        PerformanceResponseDTO::getReturnPct)
                .containsExactly("2000.00", "1000.00", "1000.00", "100.00", "100.00");
        //They never disappear in between, and what was paid in is only what really was
        assertThat(both.getDays()).extracting(PortfolioDayResponseDTO::getValue).containsExactly(
                "1000.00", "1000.00", "1500.00", "1500.00", "1600.00", "1600.00", "1600.00", "1600.00", "2000.00", "2000.00");
        assertThat(both.getDays()).extracting(PortfolioDayResponseDTO::getWithoutEarnings).containsOnly("1000.00");
        //What they gained is split by where they were at the time
        assertThat(both.getAccounts()).extracting(each -> each.getPerformance().getEarned())
                .containsExactly("400.00", "600.00");
        assertThat(both.getAccounts()).extracting(PortfolioAccountResponseDTO::isMissingOlderTransactions)
                .containsOnly(false);
        assertThat(both.getTaxToPay()).isEqualTo("0.00");
        //The same when only the share is looked at
        assertThat(portfolio(null, null, InstrumentType.STOCK).getPerformance())
                .extracting(PerformanceResponseDTO::getEarned, PerformanceResponseDTO::getPutInReturnPct)
                .containsExactly("1000.00", "100.00");
    }

    @Test
    void getPortfolio_takesMovedSharesOutOnTheirDay_whenTheyArriveNowhere() {
        money(xtb, DEPOSIT, 1, "1000");
        trade(xtb, share, BUY, 1, "10", "1000");
        price(share, 1, "100");
        price(share, 3, "150");
        trade(xtb, share, TRANSFER_OUT, 3, "10", "1000");

        PerformanceResponseDTO result = portfolio(null, null).getPerformance();

        assertThat(result).extracting(PerformanceResponseDTO::getValue, PerformanceResponseDTO::getPutIn,
                PerformanceResponseDTO::getEarned).containsExactly("0.00", "-500.00", "500.00");
    }

    @Test
    void getPortfolio_countsACurrencyConversionAsNeitherPaidInNorOut() {
        rates(rate("EUR", 1, "4.00"));
        money(xtb, DEPOSIT, 3, "1000");
        money(xtb, CONVERSION_OUT, 4, "400");
        transaction(xtb, null, CONVERSION_IN, 4, "99").setCurrency("EUR");

        PerformanceResponseDTO result = portfolio(null, null).getPerformance();

        //Only what the exchange cost is lost
        assertThat(result).extracting(PerformanceResponseDTO::getValue, PerformanceResponseDTO::getPutIn,
                PerformanceResponseDTO::getEarned).containsExactly("996.00", "1000.00", "-4.00");
    }

    @Test
    void getPortfolio_addsUpWhatWasPaidInThisYear_forYearlyLimits() {
        money(xtb, DEPOSIT, 1, "1000");
        money(xtb, DEPOSIT, 3, "500");
        //Taking money out doesn't give the limit back
        money(xtb, WITHDRAWAL, 4, "200");

        assertThat(portfolio(null, null).getAccounts().getFirst().getPaidInThisYear()).isEqualTo("1500.00");
    }

    @Test
    void getPortfolio_addsUpTaxesTheBrokerTook() {
        money(xtb, DEPOSIT, 1, "1000");
        trade(xtb, share, BUY, 2, "10", "1000");
        price(share, 2, "100");
        payout(xtb, share, DIVIDEND, 7, "30").setTax(new BigDecimal("4"));
        payout(xtb, share, TAX, 8, "5");

        assertThat(portfolio(null, null).getPerformance().getTaxes()).isEqualTo("9.00");
    }

    @Test
    void getPortfolio_estimatesBelkaTaxForTheYear_overEveryInstrument() {
        Instrument other = instrument("Other", "OTH");
        InvestmentAccount ike = account("PLN");
        ike.setAccountType(AccountType.IKE);
        money(xtb, DEPOSIT, 1, "5000");
        trade(xtb, share, BUY, 2, "10", "1000");
        trade(xtb, share, SELL, 5, "5", "700");
        trade(xtb, other, BUY, 3, "5", "500");
        trade(xtb, other, SELL, 6, "5", "450");
        //100 before the 15 taken abroad
        payout(xtb, share, DIVIDEND, 7, "85").setTax(new BigDecimal("15"));
        money(ike, DEPOSIT, 1, "1000");
        trade(ike, share, BUY, 2, "10", "1000");
        trade(ike, share, SELL, 5, "10", "1500");
        price(share, 9, "120");

        //19% of 200 earned on one sale less 50 lost on the other, and 4 more on the dividend. The IKE doesn't count.
        assertThat(portfolio(null, null).getTaxToPay()).isEqualTo("32.50");
    }

    @Test
    void getPortfolio_doesNotCountMoneyMovedBetweenAccountsAsNew() {
        InvestmentAccount other = account("PLN");
        money(xtb, DEPOSIT, 2, "1000");
        money(xtb, WITHDRAWAL, 5, "1000");
        money(other, DEPOSIT, 5, "1000");
        trade(other, share, BUY, 6, "10", "1000");
        price(share, 6, "110");

        assertThat(portfolio(null, null).getPerformance().getReturnPct()).isEqualTo("10.00");
    }

    @Test
    void getPortfolio_leavesAmountsUnknown_whileAnImportIsRunning() {
        money(xtb, DEPOSIT, 1, "1000");
        ImportBatch batch = new ImportBatch();
        batch.setAccount(xtb);
        batch.setBrokerFormat(BrokerFormat.XTB_STANDARD);
        batch.setFilename("xtb.xlsx");
        batch.setS3Key("key");
        batch.setStatus(ImportStatus.PROCESSING);
        importBatchRepository.save(batch);

        PortfolioResponseDTO result = portfolio(null, null);

        assertThat(result.getPerformance().getValue()).isNull();
        assertThat(result.getAccounts().getFirst().isImporting()).isTrue();
        assertThat(result.getAccounts().getFirst().isMissingOlderTransactions()).isFalse();
    }

    @Test
    void getPortfolio_isWorthNothing_whenThereAreNoTransactions() {
        PortfolioResponseDTO result = portfolio(null, null);

        assertThat(result.getFrom()).isNull();
        assertThat(result.getDays()).isEmpty();
        assertThat(result.getPerformance().getValue()).isEqualTo("0.00");
        assertThat(result.getAccounts().getFirst().getHoldings()).isEmpty();
    }

    @Test
    void getPortfolio_isWorthNothing_whenThePeriodEndsBeforeTheFirstTransaction() {
        money(xtb, DEPOSIT, 8, "1000");

        PortfolioResponseDTO result = portfolio(day(1), day(5));

        assertThat(result.getDays()).isEmpty();
        assertThat(result.getPerformance().getValue()).isEqualTo("0.00");
    }

    @Test
    void getPortfolio_throwsException_whenAccountBelongsToSomeoneElse() {
        assertThatThrownBy(() -> portfolioService.getPortfolio(UUID.randomUUID(), List.of(xtb.getId()), null, null, null, "PLN"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getPortfolio_throwsException_whenThePeriodHasNoLength() {
        assertThatThrownBy(() -> portfolio(day(5), day(5))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> portfolio(day(20), null)).isInstanceOf(IllegalArgumentException.class);
    }

    private PortfolioResponseDTO portfolio(LocalDate from, LocalDate to) {
        return portfolio(from, to, null);
    }

    private PortfolioResponseDTO portfolio(LocalDate from, LocalDate to, InstrumentType kind) {
        accountRepository.findByUserId(userId).forEach(account -> holdingService.recalculateHoldings(account.getId()));
        return portfolioService.getPortfolio(userId, List.of(), from, to, kind, "PLN");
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

    private InvestmentTransaction payout(InvestmentAccount account, Instrument instrument, TransactionType type, int day,
                                         String amount) {
        return transaction(account, instrument, type, day, amount);
    }

    private InvestmentTransaction trade(InvestmentAccount account, Instrument instrument, TransactionType type, int day,
                                        String quantity, String amount) {
        InvestmentTransaction trade = transaction(account, instrument, type, day, amount);
        trade.setQuantity(new BigDecimal(quantity));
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
