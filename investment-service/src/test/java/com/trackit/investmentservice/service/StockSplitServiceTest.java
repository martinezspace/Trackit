package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.HoldingResponseDTO;
import com.trackit.investmentservice.dto.StockSplitCreateDTO;
import com.trackit.investmentservice.dto.StockSplitResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@DataJpaTest
@Import({HoldingService.class, HoldingMapper.class})
class StockSplitServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 6, 15);
    private static final LocalDate SPLIT_DATE = LocalDate.of(2026, 6, 10);

    @Autowired
    private HoldingService holdingService;
    @Autowired
    private StockSplitRepository stockSplitRepository;
    @Autowired
    private InvestmentAccountRepository accountRepository;
    @Autowired
    private InstrumentRepository instrumentRepository;
    @Autowired
    private InvestmentTransactionRepository transactionRepository;
    @Autowired
    private PriceHistoryRepository priceHistoryRepository;

    @MockitoBean
    private FxRateService fxRateService;

    private StockSplitService stockSplitService;
    private Instrument nvidia;
    private InvestmentAccount first;
    private InvestmentAccount second;

    @BeforeEach
    void setUp() {
        when(fxRateService.load(any())).thenReturn(new FxRates(List.of(), TODAY));
        stockSplitService = new StockSplitService(stockSplitRepository, instrumentRepository, transactionRepository,
                holdingService, new StockSplitMapper(),
                Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC));

        nvidia = new Instrument();
        nvidia.setName("Nvidia");
        nvidia.setInstrumentType(InstrumentType.STOCK);
        nvidia.addListing("NVDA", null, "USD");
        instrumentRepository.save(nvidia);

        first = accountHolding("2");
        second = accountHolding("5");
    }

    @Test
    void addSplit_changesEveryAccountThatHoldsTheShare() {
        price(LocalDate.of(2026, 6, 9), "1200");

        stockSplitService.addSplit(nvidia.getId(), split(SPLIT_DATE, "1", "10"));

        assertThat(holding(first).getQuantity()).isEqualTo("20");
        assertThat(holding(second).getQuantity()).isEqualTo("50");
        assertThat(holding(first).getTotalInvested()).isEqualTo("1000.00");
        assertThat(holding(first).getAvgPurchasePrice()).isEqualTo("50.0000");
    }

    @Test
    void addSplit_keepsTheValue_whetherThePriceIsFromBeforeOrAfter() {
        price(LocalDate.of(2026, 6, 9), "1200");
        assertThat(holding(first).getCurrentValue()).isEqualTo("2400.00");

        stockSplitService.addSplit(nvidia.getId(), split(SPLIT_DATE, "1", "10"));
        assertThat(holding(first).getCurrentPrice()).isEqualTo("120");
        assertThat(holding(first).getCurrentValue()).isEqualTo("2400.00");

        //The first price in new shares is from the split date itself
        price(SPLIT_DATE, "121");
        assertThat(holding(first).getCurrentPrice()).isEqualTo("121");
        assertThat(holding(first).getCurrentValue()).isEqualTo("2420.00");
    }

    @Test
    void deleteSplit_putsTheOldQuantitiesBack() {
        StockSplitResponseDTO split = stockSplitService.addSplit(nvidia.getId(), split(SPLIT_DATE, "1", "10"));

        stockSplitService.deleteSplit(nvidia.getId(), UUID.fromString(split.getId()));

        assertThat(holding(first).getQuantity()).isEqualTo("2");
        assertThat(stockSplitService.getSplits(nvidia.getId())).isEmpty();
    }

    @Test
    void getSplits_returnsOldestFirst() {
        stockSplitService.addSplit(nvidia.getId(), split(SPLIT_DATE, "1", "10"));
        stockSplitService.addSplit(nvidia.getId(), split(LocalDate.of(2021, 7, 20), "1", "4"));

        assertThat(stockSplitService.getSplits(nvidia.getId()))
                .extracting(StockSplitResponseDTO::getSharesAfter).containsExactly("4", "10");
    }

    @Test
    void addSplit_throwsException_whenItHasNotHappenedYet() {
        assertThatThrownBy(() -> stockSplitService.addSplit(nvidia.getId(), split(TODAY.plusDays(1), "1", "10")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(holding(first).getQuantity()).isEqualTo("2");
    }

    @Test
    void addSplit_throwsException_whenItIsAlreadyThere() {
        stockSplitService.addSplit(nvidia.getId(), split(SPLIT_DATE, "1", "10"));

        assertThatThrownBy(() -> stockSplitService.addSplit(nvidia.getId(), split(SPLIT_DATE, "1", "10")))
                .isInstanceOf(IllegalStateException.class);
        assertThat(holding(first).getQuantity()).isEqualTo("20");
    }

    @Test
    void addSplit_throwsException_whenNothingChanges() {
        assertThatThrownBy(() -> stockSplitService.addSplit(nvidia.getId(), split(SPLIT_DATE, "1", "1.0")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void addSplit_throwsException_whenInstrumentNotFound() {
        assertThatThrownBy(() -> stockSplitService.addSplit(UUID.randomUUID(), split(SPLIT_DATE, "1", "10")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private HoldingResponseDTO holding(InvestmentAccount account) {
        return holdingService.getHoldingByInstrument(account.getId(), nvidia.getId(), account.getUserId());
    }

    private StockSplitCreateDTO split(LocalDate date, String before, String after) {
        StockSplitCreateDTO request = new StockSplitCreateDTO();
        request.setSplitDate(date);
        request.setSharesBefore(new BigDecimal(before));
        request.setSharesAfter(new BigDecimal(after));
        return request;
    }

    private InvestmentAccount accountHolding(String quantity) {
        InvestmentAccount account = new InvestmentAccount();
        account.setUserId(UUID.randomUUID());
        account.setAccountType(AccountType.BROKERAGE);
        account.setBrokerName("Trading212");
        account.setCurrency("USD");
        accountRepository.save(account);

        InvestmentTransaction trade = new InvestmentTransaction();
        trade.setAccount(account);
        trade.setInstrument(nvidia);
        trade.setTransactionType(TransactionType.BUY);
        trade.setTransactionDate(LocalDate.of(2026, 1, 5));
        trade.setQuantity(new BigDecimal(quantity));
        trade.setAmount(new BigDecimal("1000"));
        trade.setCurrency("USD");
        transactionRepository.save(trade);
        holdingService.recalculateHoldings(account.getId());
        return account;
    }

    private void price(LocalDate date, String price) {
        PriceHistory history = new PriceHistory();
        history.setListing(nvidia.getPrimaryListing());
        history.setPriceDate(date);
        history.setClosePrice(new BigDecimal(price));
        history.setCurrency("USD");
        priceHistoryRepository.save(history);
    }
}
