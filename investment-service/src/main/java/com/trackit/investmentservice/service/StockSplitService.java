package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.StockSplitCreateDTO;
import com.trackit.investmentservice.dto.StockSplitResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.mapper.StockSplitMapper;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.StockSplit;
import com.trackit.investmentservice.repository.InstrumentRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.repository.StockSplitRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

//A split belongs to the instrument, so changing one recalculates every account that traded it
@Service
@RequiredArgsConstructor
public class StockSplitService {

    private final StockSplitRepository stockSplitRepository;
    private final InstrumentRepository instrumentRepository;
    private final InvestmentTransactionRepository transactionRepository;
    private final HoldingService holdingService;
    private final StockSplitMapper stockSplitMapper;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<StockSplitResponseDTO> getSplits(UUID instrumentId) {
        findInstrument(instrumentId);
        return stockSplitRepository.findByInstrument_IdOrderBySplitDateAsc(instrumentId).stream()
                .map(stockSplitMapper::toResponseDTO)
                .toList();
    }

    @Transactional
    public StockSplitResponseDTO addSplit(UUID instrumentId, StockSplitCreateDTO request) {
        Instrument instrument = findInstrument(instrumentId);
        if (request.getSharesBefore().compareTo(request.getSharesAfter()) == 0) {
            throw new IllegalArgumentException("A split has to change the number of shares");
        }
        //Lots are stored, so a split from the future would already change them today
        if (request.getSplitDate().isAfter(LocalDate.now(clock))) {
            throw new IllegalArgumentException("A split can only be added once it has happened");
        }
        if (stockSplitRepository.existsByInstrument_IdAndSplitDate(instrumentId, request.getSplitDate())) {
            throw new IllegalStateException("This instrument already has a split on " + request.getSplitDate());
        }

        StockSplit split = new StockSplit();
        split.setInstrument(instrument);
        split.setSplitDate(request.getSplitDate());
        split.setSharesBefore(request.getSharesBefore());
        split.setSharesAfter(request.getSharesAfter());
        stockSplitRepository.save(split);

        recalculateAccounts(instrumentId);
        return stockSplitMapper.toResponseDTO(split);
    }

    @Transactional
    public void deleteSplit(UUID instrumentId, UUID splitId) {
        StockSplit split = stockSplitRepository.findByIdAndInstrument_Id(splitId, instrumentId)
                .orElseThrow(() -> new ResourceNotFoundException("Split Not Found: " + splitId));
        stockSplitRepository.delete(split);
        recalculateAccounts(instrumentId);
    }

    //Always in the same order, because each account is locked until the end
    private void recalculateAccounts(UUID instrumentId) {
        transactionRepository.findAccountsTrading(instrumentId).forEach(holdingService::recalculateHoldings);
    }

    private Instrument findInstrument(UUID instrumentId) {
        return instrumentRepository.findById(instrumentId)
                .orElseThrow(() -> new ResourceNotFoundException("Instrument Not Found: " + instrumentId));
    }
}
