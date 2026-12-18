package com.trackit.investmentservice.prices;

import com.trackit.investmentservice.dto.PriceRequestDTO;
import com.trackit.investmentservice.dto.PriceUpdateDTO;
import com.trackit.investmentservice.dto.StockSplitCreateDTO;
import com.trackit.investmentservice.fx.FxRateService;
import com.trackit.investmentservice.fx.FxRates;
import com.trackit.investmentservice.mapper.HoldingMapper;
import com.trackit.investmentservice.mapper.StockSplitMapper;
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
import com.trackit.investmentservice.repository.PriceHistoryRepository;
import com.trackit.investmentservice.repository.StockSplitRepository;
import com.trackit.investmentservice.service.HoldingService;
import com.trackit.investmentservice.service.StockSplitService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static com.trackit.investmentservice.model.TransactionType.BUY;
import static com.trackit.investmentservice.model.TransactionType.SELL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import({PriceUpdateRepository.class, HoldingService.class, HoldingMapper.class})
class PriceUpdateServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-10T06:00:00Z");

    @Autowired
    private PriceUpdateRepository priceUpdateRepository;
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
    private StockSplitRepository stockSplitRepository;
    @Autowired
    private EntityManager entityManager;

    @MockitoBean
    private FxRateService fxRateService;

    private InvestmentAccount account;
    private Instrument held;

    @BeforeEach
    void setUp() {
        when(fxRateService.load(any())).thenReturn(new FxRates(List.of(), LocalDate.of(2026, 1, 31)));
        account = new InvestmentAccount();
        account.setUserId(UUID.randomUUID());
        account.setAccountType(AccountType.BROKERAGE);
        account.setBrokerName("XTB");
        account.setCurrency("PLN");
        accountRepository.saveAndFlush(account);

        held = instrument("Held", "HLD.US");
        trade(held, BUY, 5, "10");
    }

    @Test
    void getDue_putsHeldOnesFirst_andAsksForAWholeYear() {
        Instrument sold = instrument("Sold", "SLD.US");
        trade(sold, BUY, 2, "1");
        trade(sold, SELL, 3, "1");

        assertThat(due(NOW)).extracting(PriceRequestDTO::getTicker, PriceRequestDTO::getFrom)
                .containsExactly(tuple("HLD.US", "2024-12-31"), tuple("SLD.US", "2024-12-31"));
    }

    @Test
    void getDue_asksSinceBeforeTheFirstTrade_whenThatIsOlder() {
        assertThat(due(NOW.plus(Duration.ofDays(500)))).extracting(PriceRequestDTO::getFrom)
                .containsExactly("2025-12-26");
    }

    @Test
    void getDue_leavesOutWhatCannotBeFoundOrWasNeverTraded() {
        trade(instrument("PPK fund", null), BUY, 2, "1");
        instrument("Never traded", "NVR.US");

        assertThat(due(NOW)).extracting(PriceRequestDTO::getTicker).containsExactly("HLD.US");
    }

    @Test
    void getDue_asksDailyForHeldOnes_andWeeklyForTheRest() {
        Instrument sold = instrument("Sold", "SLD.US");
        trade(sold, BUY, 2, "1");
        trade(sold, SELL, 3, "1");
        Instrument unknown = instrument("Unknown to the provider", "UNK.US");
        trade(unknown, BUY, 2, "1");
        save(update(held, "HLD.US"));
        save(update(sold, "SLD.US"));
        save(update(unknown, null));

        assertThat(due(NOW)).isEmpty();
        assertThat(due(NOW.plus(Duration.ofDays(1)))).extracting(PriceRequestDTO::getTicker).containsExactly("HLD.US");
        assertThat(due(NOW.plus(Duration.ofDays(7)))).hasSize(3);
    }

    @Test
    void getDue_remembersTheSymbol_butOnlyOfTheSameProvider() {
        save(update(held, "HELD.US"));
        Instant tomorrow = NOW.plus(Duration.ofDays(1));

        assertThat(due(tomorrow)).extracting(PriceRequestDTO::getSymbol, PriceRequestDTO::getSymbolCurrency)
                .containsExactly(tuple("HELD.US", "USD"));
        assertThat(service(NOW).getDue("OTHER")).extracting(PriceRequestDTO::getSymbol).containsExactly((String) null);
    }

    @Test
    void save_addsNewPricesAndCorrectsEarlierOnes() {
        save(update(held, "HLD.US", price(6, "50"), price(7, "51")));
        save(update(held, "HLD.US", price(7, "52"), price(8, "53")));

        assertThat(prices()).containsExactlyInAnyOrder("2026-01-06 50", "2026-01-07 52", "2026-01-08 53");
    }

    @Test
    void save_keepsPricesFromElsewhere() {
        PriceHistory manual = new PriceHistory();
        manual.setListing(held.getPrimaryListing());
        manual.setPriceDate(day(6));
        manual.setClosePrice(new BigDecimal("40"));
        manual.setCurrency("USD");
        manual.setSource("MANUAL");
        priceHistoryRepository.saveAndFlush(manual);

        save(update(held, "HLD.US", price(6, "50")));

        assertThat(prices()).containsExactly("2026-01-06 40");
    }

    @Test
    void save_addsEachSplitOnce_andNotBeforeItHappens() {
        PriceUpdateDTO update = update(held, "HLD.US", price(8, "5"));
        update.setSplits(List.of(split(8), split(20)));

        save(update);
        save(update);

        assertThat(stockSplitRepository.findByInstrument_IdOrderBySplitDateAsc(held.getId())).hasSize(1);
        assertThat(holdingService.getHoldingByInstrument(account.getId(), held.getId(), account.getUserId()).getQuantity())
                .isEqualTo("100");
    }

    @Test
    void save_throwsException_whenPricesAreInAnotherCurrency() {
        PriceUpdateDTO update = update(held, "HLD.XETRA", price(6, "50"));
        update.setCurrency("EUR");

        assertThatThrownBy(() -> save(update)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void save_fillsInAMissingCurrency() {
        held.getPrimaryListing().setCurrency(null);
        instrumentRepository.saveAndFlush(held);

        save(update(held, "HLD.US", price(6, "50")));

        assertThat(instrumentRepository.findById(held.getId()).orElseThrow().getCurrency()).isEqualTo("USD");
    }

    private List<PriceRequestDTO> due(Instant when) {
        return service(when).getDue("EODHD");
    }

    private void save(PriceUpdateDTO update) {
        service(NOW).save(update);
        entityManager.flush();
        entityManager.clear();
    }

    private PriceUpdateService service(Instant when) {
        Clock clock = Clock.fixed(when, ZoneOffset.UTC);
        return new PriceUpdateService(priceUpdateRepository, instrumentRepository, stockSplitRepository,
                new StockSplitService(stockSplitRepository, instrumentRepository, transactionRepository, holdingService,
                        new StockSplitMapper(), clock), clock);
    }

    private List<String> prices() {
        return priceHistoryRepository.findAllForInstruments(List.of(held.getId())).stream()
                .map(price -> price.getPriceDate() + " " + price.getClosePrice().stripTrailingZeros().toPlainString())
                .toList();
    }

    private static LocalDate day(int day) {
        return LocalDate.of(2026, 1, day);
    }

    private static PriceUpdateDTO update(Instrument instrument, String symbol, PriceUpdateDTO.Price... prices) {
        PriceUpdateDTO update = new PriceUpdateDTO();
        update.setInstrumentId(instrument.getId());
        update.setProvider("EODHD");
        update.setSymbol(symbol);
        update.setSymbolCurrency(symbol == null ? null : "USD");
        update.setCurrency(symbol == null ? null : "USD");
        update.setPrices(Arrays.asList(prices));
        return update;
    }

    private static PriceUpdateDTO.Price price(int day, String close) {
        PriceUpdateDTO.Price price = new PriceUpdateDTO.Price();
        price.setDate(day(day));
        price.setClose(new BigDecimal(close));
        return price;
    }

    private static StockSplitCreateDTO split(int day) {
        StockSplitCreateDTO split = new StockSplitCreateDTO();
        split.setSplitDate(day(day));
        split.setSharesBefore(BigDecimal.ONE);
        split.setSharesAfter(BigDecimal.TEN);
        return split;
    }

    private Instrument instrument(String name, String ticker) {
        Instrument instrument = new Instrument();
        instrument.setName(name);
        instrument.setInstrumentType(InstrumentType.STOCK);
        instrument.addListing(ticker, null, "USD");
        return instrumentRepository.saveAndFlush(instrument);
    }

    private void trade(Instrument instrument, TransactionType type, int day, String quantity) {
        InvestmentTransaction trade = new InvestmentTransaction();
        trade.setAccount(account);
        trade.setInstrument(instrument);
        trade.setTransactionType(type);
        trade.setTransactionDate(day(day));
        trade.setQuantity(new BigDecimal(quantity));
        trade.setPrice(new BigDecimal("50"));
        trade.setPriceCurrency("USD");
        trade.setAmount(new BigDecimal("500"));
        trade.setCurrency("PLN");
        transactionRepository.saveAndFlush(trade);
        holdingService.recalculateHoldings(account.getId());
        entityManager.flush();
    }
}
