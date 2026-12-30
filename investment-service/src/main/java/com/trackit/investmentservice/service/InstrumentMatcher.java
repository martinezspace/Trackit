package com.trackit.investmentservice.service;

import com.trackit.investmentservice.csv.ParsedTransaction;
import com.trackit.investmentservice.model.BrokerFormat;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentAlias;
import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.Listing;
import com.trackit.investmentservice.model.TransactionType;
import com.trackit.investmentservice.model.UserInstrumentName;
import com.trackit.investmentservice.repository.InstrumentAliasRepository;
import com.trackit.investmentservice.repository.InstrumentRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.repository.UserInstrumentNameRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

//Finds the instrument a file row is about: by ISIN, then by the name this broker uses for it, then by a ticker
//that names its market, such as UBER.US, so that two brokers' files lead to the same share.
//Never by a bare ticker, because different companies share tickers on different exchanges.
@Service
@RequiredArgsConstructor
public class InstrumentMatcher {

    private static final Set<TransactionType> TRADES =
            EnumSet.of(TransactionType.BUY, TransactionType.TRANSFER_IN, TransactionType.TRANSFER_OUT, TransactionType.SELL);
    private static final Set<String> COUNTRIES = Set.of(Locale.getISOCountries());
    //Most funds are registered here, whatever they invest in, so these say nothing
    private static final Set<String> FUND_COUNTRIES = Set.of("IE", "LU");

    private final InstrumentRepository instrumentRepository;
    private final InstrumentAliasRepository aliasRepository;
    private final UserInstrumentNameRepository userNameRepository;
    private final InvestmentTransactionRepository transactionRepository;

    //Null for deposits, interest and other rows without an instrument
    public Instrument findOrCreate(ParsedTransaction parsed, BrokerFormat source) {
        if (parsed.getIsin() == null && parsed.getInstrumentName() == null) return null;

        Instrument instrument = find(parsed, source).orElseGet(() -> create(parsed, source));

        //Dividends can be paid in another currency than the share trades in, so only trades tell us about listings
        if (TRADES.contains(parsed.getTransactionType())) {
            addListing(instrument, parsed.getTicker(), parsed.getPriceCurrency());
            if (source == BrokerFormat.BOSSA_STANDARD) rememberName(instrument, parsed, source);
        }
        return instrument;
    }

    //For a broker TrackIt doesn't know. Its names of shares count only for this user, and both the ticker and the name
    //lead to the share, because a dividend's row can have only one of them.
    public Instrument findOrCreateFor(InvestmentAccount account, ParsedTransaction parsed) {
        if (parsed.getIsin() == null && parsed.getInstrumentName() == null) return null;

        UUID userId = account.getUserId();
        String broker = account.getBrokerName().strip().toLowerCase(Locale.ROOT);
        List<String> names = Stream.of(parsed.getTicker(), parsed.getInstrumentName()).filter(Objects::nonNull).distinct().toList();
        Optional<Instrument> found = parsed.getIsin() != null ? instrumentRepository.findByIsin(parsed.getIsin())
                : names.stream().map(name -> userNameRepository.findByUserIdAndBrokerAndName(userId, broker, name))
                        .flatMap(Optional::stream).findFirst().map(UserInstrumentName::getInstrument);
        Instrument instrument = found.or(() -> byTickerWithMarket(parsed)).orElseGet(() -> create(parsed));

        for (String name : names) {
            if (userNameRepository.findByUserIdAndBrokerAndName(userId, broker, name).isPresent()) continue;
            UserInstrumentName known = new UserInstrumentName();
            known.setUserId(userId);
            known.setBroker(broker);
            known.setName(name);
            known.setInstrument(instrument);
            userNameRepository.save(known);
        }
        if (TRADES.contains(parsed.getTransactionType())) addListing(instrument, parsed.getTicker(), parsed.getPriceCurrency());
        return instrument;
    }

    //BOSSA's trades have an ISIN and its dividends only the name, so the name has to lead to the same share
    private void rememberName(Instrument instrument, ParsedTransaction parsed, BrokerFormat source) {
        String name = parsed.getInstrumentName();
        if (parsed.getIsin() == null || aliasRepository.findBySourceAndRawTickerIsNullAndRawName(source, name).isPresent()) return;
        saveAlias(instrument, source, null, name);
    }

    //The instrument a broker's ticker stands for, without creating one. The ISIN is null when the file doesn't say.
    public Optional<Instrument> findKnown(String isin, String ticker, BrokerFormat source) {
        return find(ParsedTransaction.builder().isin(isin).ticker(ticker).instrumentName(ticker).build(), source);
    }

    //Prices are only fetched for the primary listing, which is the first one a file had. One purchase in London would then
    //value an ETF bought in Germany ever since in dollars, so the listing that's traded most becomes the primary one.
    //Only before there are any prices, so that nobody's numbers change.
    @Transactional
    public void choosePrimaryListings(UUID accountId) {
        for (Instrument instrument : instrumentRepository.findWithoutPricesInSeveralListings(accountId)) {
            Listing primary = instrument.getPrimaryListing();
            Listing mostTraded = instrument.getListings().stream()
                    .max(Comparator.comparingLong((Listing listing) -> tradesIn(instrument, listing))
                            .thenComparing(Listing::isPrimary)).orElse(primary);
            if (tradesIn(instrument, mostTraded) == tradesIn(instrument, primary)) continue;
            //One after the other, because the database allows only one at any moment
            primary.setPrimary(false);
            instrumentRepository.flush();
            mostTraded.setPrimary(true);
        }
    }

    private long tradesIn(Instrument instrument, Listing listing) {
        return listing.getCurrency() == null ? 0
                : transactionRepository.countTrades(instrument.getId(), listing.getCurrency());
    }

    private Optional<Instrument> find(ParsedTransaction parsed, BrokerFormat source) {
        Optional<Instrument> found;
        if (parsed.getIsin() != null) {
            found = instrumentRepository.findByIsin(parsed.getIsin());
        } else {
            Optional<InstrumentAlias> alias = parsed.getTicker() != null
                    ? aliasRepository.findBySourceAndRawTicker(source, parsed.getTicker())
                    : aliasRepository.findBySourceAndRawTickerIsNullAndRawName(source, parsed.getInstrumentName());
            found = alias.map(InstrumentAlias::getInstrument);
        }
        return found.or(() -> byTickerWithMarket(parsed));
    }

    //Never one with another ISIN, which is another share
    private Optional<Instrument> byTickerWithMarket(ParsedTransaction parsed) {
        String ticker = parsed.getTicker();
        if (ticker == null || ticker.indexOf('.') <= 0) return Optional.empty();
        return instrumentRepository.findByTickerAndIsinOrNone(ticker, parsed.getIsin()).stream().findFirst();
    }

    private Instrument create(ParsedTransaction parsed, BrokerFormat source) {
        Instrument instrument = create(parsed);
        if (parsed.getIsin() == null) {
            saveAlias(instrument, source, parsed.getTicker(), parsed.getInstrumentName());
        }
        return instrument;
    }

    private Instrument create(ParsedTransaction parsed) {
        Instrument instrument = new Instrument();
        instrument.setIsin(parsed.getIsin());
        instrument.setName(parsed.getInstrumentName() != null ? parsed.getInstrumentName() : parsed.getIsin());
        instrument.setInstrumentType(typeOf(parsed));
        instrument.setCountry(countryOf(parsed, instrument.getInstrumentType()));
        instrument.setConfirmed(parsed.getIsin() != null);
        instrument.addListing(parsed.getTicker(), null, null);
        return instrumentRepository.save(instrument);
    }

    private void saveAlias(Instrument instrument, BrokerFormat source, String ticker, String name) {
        InstrumentAlias alias = new InstrumentAlias();
        alias.setSource(source);
        alias.setRawTicker(ticker);
        alias.setRawName(name);
        alias.setInstrument(instrument);
        aliasRepository.save(alias);
    }

    private InstrumentType typeOf(ParsedTransaction parsed) {
        if (parsed.getInstrumentType() != null) return parsed.getInstrumentType();
        //Trading 212 doesn't say, so a stock is only a guess until the user confirms it
        return isPpkFund(parsed) ? InstrumentType.FUND : InstrumentType.STOCK;
    }

    //Also a guess: where the share is registered, or else where it trades. Null when neither says anything.
    private String countryOf(ParsedTransaction parsed, InstrumentType type) {
        if (type != InstrumentType.STOCK) return null;
        String ticker = parsed.getTicker();
        String code = null;
        if (parsed.getIsin() != null) {
            code = parsed.getIsin().substring(0, 2);
        } else if (ticker != null && ticker.contains(".")) {
            code = ticker.substring(ticker.lastIndexOf('.') + 1);
        }
        if ("UK".equals(code)) return "GB";
        return code != null && COUNTRIES.contains(code) && !FUND_COUNTRIES.contains(code) ? code : null;
    }

    //Only PPK funds come without a ticker
    private static boolean isPpkFund(ParsedTransaction parsed) {
        return parsed.getTicker() == null && parsed.getIsin() == null;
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
