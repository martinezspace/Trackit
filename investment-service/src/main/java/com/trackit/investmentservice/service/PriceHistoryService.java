package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.PriceHistoryCreateDTO;
import com.trackit.investmentservice.dto.PriceHistoryResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.mapper.PriceHistoryMapper;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.PriceHistory;
import com.trackit.investmentservice.repository.InstrumentRepository;
import com.trackit.investmentservice.repository.PriceHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PriceHistoryService {

    private final PriceHistoryRepository priceHistoryRepository;
    private final InstrumentRepository instrumentRepository;
    private final PriceHistoryMapper priceHistoryMapper;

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

    //Commands
    //Save a new price - called by PriceWorker after fetching from Alpha Vantage
    //Holdings pick it up by themselves, because their value is worked out on request
    @Transactional
    public PriceHistoryResponseDTO savePrice(PriceHistoryCreateDTO request) {
        Instrument instrument = instrumentRepository.findById(request.getInstrumentId())
                .orElseThrow(() -> new ResourceNotFoundException("Instrument Not Found: " + request.getInstrumentId()));

        //Skip if price already exists for this date
        if (priceHistoryRepository.existsForDate(
                request.getInstrumentId(), request.getPriceDate())) {
            return priceHistoryRepository
                    .findLatest(request.getInstrumentId())
                    .map(priceHistoryMapper::toResponseDTO)
                    .orElseThrow();
        }

        //Use currency from request if provided, otherwise fall back to instrument currency
        if (request.getCurrency() == null || request.getCurrency().isEmpty()) {
            if (instrument.getCurrency() == null) {
                throw new IllegalArgumentException("Currency is required, because this instrument's isn't known");
            }
            request.setCurrency(instrument.getCurrency());
        }

        //Save new price
        PriceHistory saved = priceHistoryRepository.save(priceHistoryMapper.toEntity(request, instrument));


        return priceHistoryMapper.toResponseDTO(saved);
    }
}
