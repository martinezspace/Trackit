package com.trackit.investmentservice.service;

import com.trackit.investmentservice.csv.ParsedTransaction;
import com.trackit.investmentservice.model.BrokerFormat;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentAlias;
import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.Listing;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.investmentservice.repository.InstrumentAliasRepository;
import com.trackit.investmentservice.repository.InstrumentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Objects;
import java.util.Optional;

//Finds the instrument a file row is about: by ISIN, then by the name this broker uses for it
//Never by ticker alone, because different companies share tickers on different exchanges
@Service
@RequiredArgsConstructor
public class InstrumentMatcher {

    private final InstrumentRepository instrumentRepository;
    private final InstrumentAliasRepository aliasRepository;

    //Null for deposits, interest and other rows without an instrument
    public Instrument findOrCreate(ParsedTransaction parsed, BrokerFormat source) {
        if (parsed.getIsin() == null && parsed.getInstrumentName() == null) return null;

        Instrument instrument = find(parsed, source).orElseGet(() -> create(parsed, source));

        //Dividends can be paid in another currency than the share trades in, so only trades tell us about listings
        if (parsed.getTransactionType() == TransactionType.BUY || parsed.getTransactionType() == TransactionType.SELL) {
            addListing(instrument, parsed.getTicker(), parsed.getPriceCurrency());
        }
        return instrument;
    }

    private Optional<Instrument> find(ParsedTransaction parsed, BrokerFormat source) {
        if (parsed.getIsin() != null) return instrumentRepository.findByIsin(parsed.getIsin());

        Optional<InstrumentAlias> alias = parsed.getTicker() != null
                ? aliasRepository.findBySourceAndRawTicker(source, parsed.getTicker())
                : aliasRepository.findBySourceAndRawTickerIsNullAndRawName(source, parsed.getInstrumentName());
        return alias.map(InstrumentAlias::getInstrument);
    }

    private Instrument create(ParsedTransaction parsed, BrokerFormat source) {
        Instrument instrument = new Instrument();
        instrument.setIsin(parsed.getIsin());
        instrument.setName(parsed.getInstrumentName() != null ? parsed.getInstrumentName() : parsed.getIsin());
        instrument.setInstrumentType(typeOf(parsed));
        instrument.setConfirmed(parsed.getIsin() != null);
        instrument.addListing(parsed.getTicker(), null, null);
        instrumentRepository.save(instrument);

        if (parsed.getIsin() == null) {
            InstrumentAlias alias = new InstrumentAlias();
            alias.setSource(source);
            alias.setRawTicker(parsed.getTicker());
            alias.setRawName(parsed.getInstrumentName());
            alias.setInstrument(instrument);
            aliasRepository.save(alias);
        }
        return instrument;
    }

    private InstrumentType typeOf(ParsedTransaction parsed) {
        if (parsed.getInstrumentType() != null) return parsed.getInstrumentType();
        //Only PPK funds come without a ticker
        return parsed.getTicker() == null && parsed.getIsin() == null ? InstrumentType.FUND : InstrumentType.STOCK;
    }

    private void addListing(Instrument instrument, String ticker, String currency) {
        for (Listing listing : instrument.getListings()) {
            if (!Objects.equals(listing.getTicker(), ticker)) continue;
            if (currency == null || currency.equals(listing.getCurrency())) return;
            if (listing.getCurrency() == null) {
                listing.setCurrency(currency);
                return;
            }
        }
        instrument.addListing(ticker, null, currency);
        instrumentRepository.save(instrument);
    }
}
