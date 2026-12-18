package com.trackit.investmentservice.prices;

import com.trackit.investmentservice.dto.PriceRequestDTO;
import com.trackit.investmentservice.dto.PriceUpdateDTO;
import com.trackit.investmentservice.dto.StockSplitCreateDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.Listing;
import com.trackit.investmentservice.repository.InstrumentRepository;
import com.trackit.investmentservice.repository.StockSplitRepository;
import com.trackit.investmentservice.service.StockSplitService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;
import java.util.List;

//Says which instruments need prices, and saves what price-worker found out about them
@Service
@RequiredArgsConstructor
public class PriceUpdateService {

    private static final Logger log = LoggerFactory.getLogger(PriceUpdateService.class);

    //A bit less than a day and a week, so that a daily run doesn't miss one by a few minutes
    private static final Duration HELD = Duration.ofHours(20);
    private static final Duration OTHERS = Duration.ofDays(6);
    //So that the chart of something bought yesterday also shows a whole year. The extra days are for weekends and holidays.
    private static final Period AT_LEAST = Period.ofYears(1).plusDays(10);
    //The first trade needs an earlier price too
    private static final int DAYS_BEFORE_FIRST_TRADE = 10;

    private final PriceUpdateRepository repository;
    private final InstrumentRepository instrumentRepository;
    private final StockSplitRepository stockSplitRepository;
    private final StockSplitService stockSplitService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<PriceRequestDTO> getDue(String provider) {
        Instant now = clock.instant();
        return repository.findDue(provider, now.minus(HELD), now.minus(OTHERS)).stream()
                .map(this::toDTO).toList();
    }

    //Prices and splits together, because either one alone would make the value wrong after a split
    @Transactional
    public void save(PriceUpdateDTO update) {
        Instrument instrument = instrumentRepository.findById(update.getInstrumentId())
                .orElseThrow(() -> new ResourceNotFoundException("Instrument Not Found: " + update.getInstrumentId()));
        Listing listing = instrument.getPrimaryListing();

        if (!update.getPrices().isEmpty()) {
            if (update.getCurrency() == null) throw new IllegalArgumentException("Prices need a currency");
            if (listing.getCurrency() != null && !listing.getCurrency().equals(update.getCurrency())) {
                throw new IllegalArgumentException("This instrument trades in another currency than these prices");
            }
            //Some files don't say it, such as XTB's for London
            listing.setCurrency(update.getCurrency());
        }
        int changed = repository.savePrices(listing.getId(), update.getProvider(), update.getCurrency(), update.getPrices());
        repository.saveSymbol(listing.getId(), update.getProvider(), update.getSymbol(), update.getSymbolCurrency(),
                clock.instant());
        long splits = update.getSplits().stream().filter(split -> addSplit(instrument, split)).count();
        log.info("Prices of instrument {}: {} new or corrected, {} new splits", instrument.getId(), changed, splits);
    }

    //Announced splits are added once they have happened
    private boolean addSplit(Instrument instrument, StockSplitCreateDTO split) {
        if (split.getSplitDate().isAfter(LocalDate.now(clock))
                || stockSplitRepository.existsByInstrument_IdAndSplitDate(instrument.getId(), split.getSplitDate())) {
            return false;
        }
        stockSplitService.addSplit(instrument.getId(), split);
        return true;
    }

    private PriceRequestDTO toDTO(PriceRequest request) {
        PriceRequestDTO response = new PriceRequestDTO();
        response.setInstrumentId(request.instrumentId().toString());
        response.setTicker(request.ticker());
        response.setIsin(request.isin());
        response.setCurrency(request.currency());
        response.setSymbol(request.symbol());
        response.setSymbolCurrency(request.symbolCurrency());
        LocalDate firstTrade = request.from().minusDays(DAYS_BEFORE_FIRST_TRADE);
        LocalDate yearAgo = LocalDate.now(clock).minus(AT_LEAST);
        response.setFrom((firstTrade.isBefore(yearAgo) ? firstTrade : yearAgo).toString());
        return response;
    }
}
