package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.InstrumentPricesResponseDTO;
import com.trackit.investmentservice.dto.PriceHistoryResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.mapper.PriceHistoryMapper;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.PriceHistory;
import com.trackit.investmentservice.repository.InstrumentRepository;
import com.trackit.investmentservice.repository.PriceHistoryRepository;
import com.trackit.investmentservice.repository.StockSplitRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PriceHistoryService {

    private final PriceHistoryRepository priceHistoryRepository;
    private final PriceHistoryMapper priceHistoryMapper;
    private final InstrumentRepository instrumentRepository;
    private final StockSplitRepository stockSplitRepository;

    //Queries
    //Latest price for an instrument - used by frontend for current price display
    public PriceHistoryResponseDTO getLatestPrice(UUID instrumentId) {
        return priceHistoryRepository.findLatest(instrumentId)
                .map(priceHistoryMapper::toResponseDTO)
                .orElseThrow(() -> new ResourceNotFoundException("No Price History Found For Instrument: " + instrumentId));
    }

    //Price history for a date range - used for portfolio charts
    public List<PriceHistoryResponseDTO> getPriceHistory(UUID instrumentId, LocalDate from, LocalDate to) {
        return priceHistoryRepository
                .findBetween(instrumentId, from, to)
                .stream()
                .map(priceHistoryMapper::toResponseDTO)
                .collect(Collectors.toList());
    }

    //Every price of any instrument in shares of today, also one the user doesn't own, as on someone else's post
    @Transactional(readOnly = true)
    public InstrumentPricesResponseDTO getPrices(UUID instrumentId) {
        Instrument instrument = instrumentRepository.findById(instrumentId)
                .orElseThrow(() -> new ResourceNotFoundException("Instrument Not Found: " + instrumentId));
        List<PriceHistory> prices = priceHistoryRepository.findAllForInstruments(List.of(instrumentId)).stream()
                .sorted(Comparator.comparing(PriceHistory::getPriceDate))
                .toList();
        SplitHistory splits = new SplitHistory(stockSplitRepository.findByInstrument_IdOrderBySplitDateAsc(instrumentId));
        //Prices in another currency can't be on the same line
        String currency = prices.isEmpty() ? instrument.getCurrency() : prices.getLast().getCurrency();

        return new InstrumentPricesResponseDTO(instrumentId.toString(), instrument.getName(), instrument.getTicker(), currency,
                prices.stream()
                        .filter(price -> price.getCurrency().equals(currency))
                        .map(price -> new InstrumentPricesResponseDTO.Day(price.getPriceDate().toString(),
                                splits.priceToday(price.getClosePrice(), price.getPriceDate()).toPlainString()))
                        .toList());
    }
}
