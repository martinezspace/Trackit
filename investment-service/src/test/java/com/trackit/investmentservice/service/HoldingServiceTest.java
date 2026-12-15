package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.HoldingResponseDTO;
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
import com.trackit.investmentservice.repository.InstrumentRepository;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.repository.LotRepository;
import com.trackit.investmentservice.repository.PriceHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static com.trackit.investmentservice.model.TransactionType.BUY;
import static com.trackit.investmentservice.model.TransactionType.DIVIDEND;
import static com.trackit.investmentservice.model.TransactionType.SELL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import({HoldingService.class, HoldingMapper.class})
class HoldingServiceTest {

    @Autowired
    private HoldingService holdingService;
    @Autowired
    private InvestmentAccountRepository accountRepository;
    @Autowired
    private InstrumentRepository instrumentRepository;
    @Autowired
    private InvestmentTransactionRepository transactionRepository;
    @Autowired
    private PriceHistoryRepository priceHistoryRepository;
    @Autowired
    private LotRepository lotRepository;

    @MockitoBean
    private FxRateService fxRateService;

    private final UUID userId = UUID.randomUUID();
    private InvestmentAccount account;
    private Instrument apple;

    @BeforeEach
    void setUp() {
        account = new InvestmentAccount();
        account.setUserId(userId);
        account.setAccountType(AccountType.BROKERAGE);
        account.setBrokerName("XTB");
        account.setCurrency("EUR");
        accountRepository.save(account);
        apple = instrument("Apple", "AAPL");

        when(fxRateService.load(any())).thenReturn(new FxRates(List.of(
                new FxRate("EUR", LocalDate.of(2025, 12, 31), new BigDecimal("4.00")),
                new FxRate("USD", LocalDate.of(2025, 12, 31), new BigDecimal("3.20")),
                new FxRate("EUR", LocalDate.of(2026, 6, 1), new BigDecimal("4.50")),
                new FxRate("USD", LocalDate.of(2026, 6, 1), new BigDecimal("3.60"))),
                LocalDate.of(2026, 12, 31)));
    }

    //N3: this used to be 10 x 150 USD minus 1000 EUR = 500
    @Test
    void getAllHoldings_convertsPriceBeforeCalculatingProfit() {
        trade(BUY, 1, "10", "1000");
        price(apple, LocalDate.of(2026, 6, 1), "150");
        holdingService.recalculateHoldings(account.getId());

        HoldingResponseDTO holding = onlyHolding();

        assertThat(holding.getCurrency()).isEqualTo("EUR");
        assertThat(holding.getTotalInvested()).isEqualTo("1000.00");
        //1500 USD x 3.60 / 4.50
        assertThat(holding.getCurrentValue()).isEqualTo("1200.00");
        assertThat(holding.getUnrealizedPnL()).isEqualTo("200.00");
        assertThat(holding.getUnrealizedPnlPct()).isEqualTo("20.00");
        //5400 now, minus 1000 EUR at 4.00
        assertThat(holding.getUnrealizedPnlPln()).isEqualTo("1400.00");
        assertThat(holding.getCurrentPrice()).isEqualTo("150");
        assertThat(holding.getPriceCurrency()).isEqualTo("USD");
    }

    //D10: saving an older price used to overwrite the current one
    @Test
    void getAllHoldings_usesNewestPrice_whenAnOlderOneIsAddedLater() {
        trade(BUY, 1, "10", "1000");
        price(apple, LocalDate.of(2026, 6, 2), "150");
        price(apple, LocalDate.of(2026, 3, 1), "90");
        holdingService.recalculateHoldings(account.getId());

        assertThat(onlyHolding().getCurrentPrice()).isEqualTo("150");
        assertThat(onlyHolding().getPriceDate()).isEqualTo("2026-06-02");
    }

    @Test
    void getAllHoldings_keepsRealizedProfit_whenEverythingWasSold() {
        trade(SELL, 2, "10", "1300");
        trade(BUY, 1, "10", "1000");
        holdingService.recalculateHoldings(account.getId());

        HoldingResponseDTO holding = onlyHolding();

        assertThat(holding.getQuantity()).isEqualTo("0");
        assertThat(holding.getRealizedPnL()).isEqualTo("300.00");
        assertThat(holding.getRealizedPnlPln()).isEqualTo("1200.00");
        assertThat(holding.getCurrentValue()).isEqualTo("0.00");
        assertThat(holding.getAvgPurchasePrice()).isNull();
        assertThat(holding.getMissingQuantity()).isEqualTo("0");
    }

    @Test
    void getAllHoldings_reportsMissingPurchases() {
        trade(SELL, 2, "10", "1300");
        holdingService.recalculateHoldings(account.getId());

        assertThat(onlyHolding().getMissingQuantity()).isEqualTo("10");
        assertThat(onlyHolding().getRealizedPnL()).isEqualTo("0.00");
    }

    @Test
    void getAllHoldings_leavesValueUnknown_whenThereIsNoPrice() {
        trade(BUY, 1, "10", "1000");
        holdingService.recalculateHoldings(account.getId());

        assertThat(onlyHolding().getTotalInvested()).isEqualTo("1000.00");
        assertThat(onlyHolding().getCurrentValue()).isNull();
        assertThat(onlyHolding().getUnrealizedPnL()).isNull();
    }

    @Test
    void getAllHoldings_usesTheLastTradePrice_untilThereIsANewerMarketPrice() {
        InvestmentTransaction trade = trade(BUY, 5, "10", "1000");
        trade.setPrice(new BigDecimal("125"));
        trade.setPriceCurrency("USD");
        price(apple, LocalDate.of(2026, 1, 2), "90");
        holdingService.recalculateHoldings(account.getId());

        assertThat(onlyHolding().getCurrentPrice()).isEqualTo("125");
        assertThat(onlyHolding().getPriceDate()).isEqualTo("2026-01-05");
        assertThat(onlyHolding().getPriceSource()).isEqualTo("TRADE");

        price(apple, LocalDate.of(2026, 1, 5), "130");
        assertThat(onlyHolding().getCurrentPrice()).isEqualTo("130");
        assertThat(onlyHolding().getPriceSource()).isEqualTo("MARKET");
    }

    @Test
    void recalculateHoldings_ignoresCancelledTradesAndDividends_whenRepeated() {
        trade(BUY, 1, "10", "1000");
        InvestmentTransaction second = trade(BUY, 2, "5", "600");
        trade(DIVIDEND, 3, null, "12");
        holdingService.recalculateHoldings(account.getId());
        assertThat(onlyHolding().getQuantity()).isEqualTo("15");

        second.setCancelledAt(Instant.now());
        holdingService.recalculateHoldings(account.getId());

        assertThat(onlyHolding().getQuantity()).isEqualTo("10");
        assertThat(lotRepository.findByAccount_IdOrderByOpenedOnAsc(account.getId())).hasSize(1);
    }

    @Test
    void findInstrumentsWithActiveHoldings_returnsOnlyWhatIsStillHeld() {
        Instrument sold = instrument("Sold", "SOLD");
        trade(BUY, 1, "10", "1000");
        trade(sold, BUY, 1, "1", "100");
        trade(sold, SELL, 2, "1", "100");
        holdingService.recalculateHoldings(account.getId());

        assertThat(instrumentRepository.findInstrumentsWithActiveHoldings()).containsExactly(apple);
    }

    @Test
    void getHoldingByInstrument_throwsException_whenNotHeld() {
        assertThatThrownBy(() -> holdingService.getHoldingByInstrument(account.getId(), apple.getId(), userId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Holding Not Found For Instrument");
    }

    @Test
    void getAllHoldings_throwsException_whenAccountBelongsToSomeoneElse() {
        assertThatThrownBy(() -> holdingService.getAllHoldingsForAccount(account.getId(), UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Account Not Found");
    }

    @Test
    void recalculateHoldings_throwsException_whenAccountNotFound() {
        assertThatThrownBy(() -> holdingService.recalculateHoldings(UUID.randomUUID()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private HoldingResponseDTO onlyHolding() {
        List<HoldingResponseDTO> holdings = holdingService.getAllHoldingsForAccount(account.getId(), userId);
        assertThat(holdings).hasSize(1);
        return holdings.get(0);
    }

    private Instrument instrument(String name, String ticker) {
        Instrument instrument = new Instrument();
        instrument.setName(name);
        instrument.setInstrumentType(InstrumentType.STOCK);
        instrument.addListing(ticker, null, "USD");
        return instrumentRepository.save(instrument);
    }

    private InvestmentTransaction trade(TransactionType type, int day, String quantity, String amount) {
        return trade(apple, type, day, quantity, amount);
    }

    private InvestmentTransaction trade(
            Instrument instrument, TransactionType type, int day, String quantity, String amount) {
        InvestmentTransaction trade = new InvestmentTransaction();
        trade.setAccount(account);
        trade.setInstrument(instrument);
        trade.setTransactionType(type);
        trade.setTransactionDate(LocalDate.of(2026, 1, day));
        trade.setQuantity(quantity == null ? null : new BigDecimal(quantity));
        trade.setAmount(new BigDecimal(amount));
        trade.setCurrency("EUR");
        return transactionRepository.save(trade);
    }

    private void price(Instrument instrument, LocalDate date, String price) {
        PriceHistory history = new PriceHistory();
        history.setListing(instrument.getPrimaryListing());
        history.setPriceDate(date);
        history.setClosePrice(new BigDecimal(price));
        history.setCurrency("USD");
        priceHistoryRepository.save(history);
    }
}
