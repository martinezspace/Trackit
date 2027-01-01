package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.InstrumentPricesResponseDTO;
import com.trackit.investmentservice.dto.PriceHistoryResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.mapper.PriceHistoryMapper;
import com.trackit.investmentservice.model.*;
import com.trackit.investmentservice.repository.InstrumentRepository;
import com.trackit.investmentservice.repository.PriceHistoryRepository;
import com.trackit.investmentservice.repository.StockSplitRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class PriceHistoryServiceTest {

    @Mock
    private PriceHistoryRepository priceHistoryRepository;

    @Mock
    private PriceHistoryMapper priceHistoryMapper;

    @Mock
    private InstrumentRepository instrumentRepository;

    @Mock
    private StockSplitRepository stockSplitRepository;

    @InjectMocks
    private PriceHistoryService priceHistoryService;

    private UUID instrumentId;
    private Instrument testInstrument;
    private PriceHistory testPriceHistory;
    private PriceHistoryResponseDTO testResponseDTO;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);

        instrumentId = UUID.randomUUID();

        testInstrument = new Instrument();
        testInstrument.setIsin("IE00B5BMR087");
        testInstrument.setName("iShares Core S&P 500");
        testInstrument.setInstrumentType(InstrumentType.ETF);
        testInstrument.addListing("CSPX", null, "USD");

        testPriceHistory = new PriceHistory();
        testPriceHistory.setListing(testInstrument.getPrimaryListing());
        testPriceHistory.setPriceDate(LocalDate.of(2024, 3, 15));
        testPriceHistory.setClosePrice(new BigDecimal("520.7500"));
        testPriceHistory.setCurrency("USD");
        testPriceHistory.setSource("EODHD");

        testResponseDTO = new PriceHistoryResponseDTO();
        testResponseDTO.setInstrumentId(instrumentId.toString());
        testResponseDTO.setInstrumentTicker("CSPX");
        testResponseDTO.setPriceDate("2024-03-15");
        testResponseDTO.setClosePrice("520.7500");
        testResponseDTO.setCurrency("USD");
        testResponseDTO.setSource("EODHD");
    }

    // getLatestPrice
    @Test
    void getLatestPrice_returnsDTO_whenPriceExists() {
        when(priceHistoryRepository.findLatest(instrumentId))
                .thenReturn(Optional.of(testPriceHistory));
        when(priceHistoryMapper.toResponseDTO(testPriceHistory))
                .thenReturn(testResponseDTO);

        PriceHistoryResponseDTO result = priceHistoryService.getLatestPrice(instrumentId);

        assertThat(result.getClosePrice()).isEqualTo("520.7500");
        assertThat(result.getInstrumentTicker()).isEqualTo("CSPX");
    }

    @Test
    void getLatestPrice_throwsException_whenNoPriceExists() {
        when(priceHistoryRepository.findLatest(instrumentId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> priceHistoryService.getLatestPrice(instrumentId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("No Price History Found For Instrument");
    }

    // getPriceHistory
    @Test
    void getPriceHistory_returnsList_forDateRange() {
        LocalDate from = LocalDate.of(2024, 1, 1);
        LocalDate to = LocalDate.of(2024, 3, 31);

        when(priceHistoryRepository.findBetween(
                instrumentId, from, to))
                .thenReturn(List.of(testPriceHistory));
        when(priceHistoryMapper.toResponseDTO(testPriceHistory))
                .thenReturn(testResponseDTO);

        List<PriceHistoryResponseDTO> result = priceHistoryService.getPriceHistory(instrumentId, from, to);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getPriceDate()).isEqualTo("2024-03-15");
    }

    @Test
    void getPriceHistory_returnsEmptyList_whenNoPricesInRange() {
        LocalDate from = LocalDate.of(2020, 1, 1);
        LocalDate to = LocalDate.of(2020, 12, 31);

        when(priceHistoryRepository.findBetween(
                instrumentId, from, to))
                .thenReturn(List.of());

        List<PriceHistoryResponseDTO> result = priceHistoryService.getPriceHistory(instrumentId, from, to);

        assertThat(result).isEmpty();
    }

    // getPrices
    @Test
    void getPrices_countsInSharesOfToday_oldestFirst() {
        StockSplit split = new StockSplit();
        split.setSplitDate(LocalDate.of(2024, 3, 15));
        split.setSharesBefore(BigDecimal.ONE);
        split.setSharesAfter(BigDecimal.TEN);
        when(instrumentRepository.findById(instrumentId)).thenReturn(Optional.of(testInstrument));
        when(priceHistoryRepository.findAllForInstruments(List.of(instrumentId)))
                .thenReturn(List.of(testPriceHistory, price(LocalDate.of(2024, 3, 14), "5200", "USD"),
                        price(LocalDate.of(2024, 3, 13), "4800", "EUR")));
        when(stockSplitRepository.findByInstrument_IdOrderBySplitDateAsc(instrumentId)).thenReturn(List.of(split));

        InstrumentPricesResponseDTO result = priceHistoryService.getPrices(instrumentId);

        assertThat(result.name()).isEqualTo("iShares Core S&P 500");
        assertThat(result.ticker()).isEqualTo("CSPX");
        assertThat(result.currency()).isEqualTo("USD");
        //The one in euro is left out
        assertThat(result.days()).extracting(InstrumentPricesResponseDTO.Day::date).containsExactly("2024-03-14", "2024-03-15");
        assertThat(new BigDecimal(result.days().getFirst().price())).isEqualByComparingTo("520");
        assertThat(new BigDecimal(result.days().getLast().price())).isEqualByComparingTo("520.75");
    }

    @Test
    void getPrices_isEmpty_whenNoPriceIsKnown() {
        when(instrumentRepository.findById(instrumentId)).thenReturn(Optional.of(testInstrument));

        assertThat(priceHistoryService.getPrices(instrumentId).days()).isEmpty();
    }

    @Test
    void getPrices_throwsException_whenInstrumentIsUnknown() {
        assertThatThrownBy(() -> priceHistoryService.getPrices(instrumentId)).isInstanceOf(ResourceNotFoundException.class);
    }

    private PriceHistory price(LocalDate date, String amount, String currency) {
        PriceHistory price = new PriceHistory();
        price.setListing(testInstrument.getPrimaryListing());
        price.setPriceDate(date);
        price.setClosePrice(new BigDecimal(amount));
        price.setCurrency(currency);
        return price;
    }
}
