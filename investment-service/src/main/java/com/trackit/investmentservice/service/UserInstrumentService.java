package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.InstrumentConfirmDTO;
import com.trackit.investmentservice.dto.UserInstrumentResponseDTO;
import com.trackit.investmentservice.exception.ResourceNotFoundException;
import com.trackit.investmentservice.mapper.UserInstrumentMapper;
import com.trackit.investmentservice.model.AccountType;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InstrumentDetails;
import com.trackit.investmentservice.model.InstrumentType;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.InvestmentTransaction;
import com.trackit.investmentservice.model.Listing;
import com.trackit.investmentservice.model.StockSplit;
import com.trackit.investmentservice.model.UserInstrument;
import com.trackit.investmentservice.prices.LogoAddress;
import com.trackit.investmentservice.prices.PriceUpdateRepository;
import com.trackit.investmentservice.repository.InstrumentRepository;
import com.trackit.investmentservice.repository.InvestmentAccountRepository;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.repository.StockSplitRepository;
import com.trackit.investmentservice.repository.UserInstrumentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

//Lets a user say what their instruments are, and which ones are the same share at two brokers
//Nothing here changes another user's numbers
@Service
@RequiredArgsConstructor
public class UserInstrumentService {

    private final InstrumentRepository instrumentRepository;
    private final UserInstrumentRepository userInstrumentRepository;
    private final InvestmentTransactionRepository transactionRepository;
    private final InvestmentAccountRepository accountRepository;
    private final StockSplitRepository stockSplitRepository;
    private final HoldingService holdingService;
    private final UserInstrumentMapper mapper;
    private final PriceUpdateRepository priceUpdateRepository;

    //Queries

    @Transactional(readOnly = true)
    public List<UserInstrumentResponseDTO> getAll(UUID userId) {
        List<Instrument> instruments = instrumentRepository.findTradedBy(userId);
        Map<UUID, UserInstrument> choices = findChoices(userId);
        Set<UUID> onOki = instrumentRepository.findIdsTradedOn(userId, AccountType.OKI);
        Map<UUID, String> symbols = priceUpdateRepository.findSymbols(instruments.stream().map(Instrument::getId).toList());
        return instruments.stream()
                .map(instrument -> {
                    UserInstrumentResponseDTO response = toResponseDTO(instrument, instruments, choices, onOki);
                    response.setLogoUrl(LogoAddress.of(instrument.getIsin(), symbols.get(instrument.getId())).orElse(null));
                    return response;
                })
                .toList();
    }

    //Commands

    @Transactional
    public UserInstrumentResponseDTO confirm(UUID userId, UUID instrumentId, InstrumentConfirmDTO request) {
        Instrument instrument = findTraded(userId, instrumentId);
        requireNoTreasuryBond(isTreasuryBond(instrument) || request.getType() == InstrumentType.TREASURY_BOND);
        UserInstrument choice = findOrCreateChoice(userId, instrument);
        //An answer about another kind doesn't say anything about this one
        if (request.getOkiTaxFree() != null || request.getType() != choice.getType()) {
            choice.setOkiTaxFree(request.getOkiTaxFree());
        }
        choice.setType(request.getType());
        choice.setCountry(request.getCountry());
        userInstrumentRepository.save(choice);
        return getOne(userId, instrumentId);
    }

    //Every transaction of the user moves to the other instrument, also those imported later
    @Transactional
    public UserInstrumentResponseDTO merge(UUID userId, UUID instrumentId, UUID intoInstrumentId) {
        Instrument instrument = findTraded(userId, instrumentId);
        Instrument into = findTraded(userId, intoInstrumentId);
        UserInstrument choice = findOrCreateChoice(userId, instrument);
        UserInstrument intoChoice = findOrCreateChoice(userId, into);
        requireMergeable(instrument, into);
        //Only while an import is running, because its new rows are moved at the end
        if (intoChoice.getMergedInto() != null) {
            throw new IllegalStateException("The instrument that stays is already merged into another one");
        }

        choice.setMergedInto(into);
        userInstrumentRepository.save(choice);
        //No need to ask the same question twice
        if (choice.isConfirmed() && !intoChoice.isConfirmed()) {
            intoChoice.setType(choice.getType());
            intoChoice.setCountry(choice.getCountry());
            intoChoice.setOkiTaxFree(choice.getOkiTaxFree());
            userInstrumentRepository.save(intoChoice);
        }
        //What was merged into this one before has to follow it
        userInstrumentRepository.findByUserIdAndMergedIntoIsNotNull(userId).stream()
                .filter(earlier -> earlier.getMergedInto().getId().equals(instrumentId))
                .forEach(earlier -> earlier.setMergedInto(into));

        recalculateAccounts(userId);
        return getOne(userId, intoInstrumentId);
    }

    @Transactional
    public void undoMerge(UUID userId, UUID instrumentId) {
        UserInstrument choice = userInstrumentRepository.findByUserIdAndInstrument_Id(userId, instrumentId)
                .filter(found -> found.getMergedInto() != null)
                .orElseThrow(() -> new ResourceNotFoundException("Merged instrument not found: " + instrumentId));
        choice.setMergedInto(null);
        transactionRepository.findByAccount_UserIdAndOriginalInstrument_Id(userId, instrumentId)
                .forEach(InvestmentTransaction::moveBack);

        recalculateAccounts(userId);
    }

    //Helpers

    private void requireMergeable(Instrument instrument, Instrument into) {
        if (instrument.getId().equals(into.getId())) {
            throw new IllegalArgumentException("An instrument can't be merged into itself");
        }
        requireNoTreasuryBond(isTreasuryBond(instrument) || isTreasuryBond(into));
        if (instrument.getIsin() != null && into.getIsin() != null) {
            throw new IllegalArgumentException("These have different ISINs, so they aren't the same instrument");
        }
        if (instrument.getIsin() != null) {
            throw new IllegalArgumentException("Merge the other way round, so that the one with an ISIN stays");
        }
        //Otherwise the older trades would suddenly count in the wrong number of shares
        List<StockSplit> kept = stockSplitRepository.findByInstrument_IdOrderBySplitDateAsc(into.getId());
        boolean splitsAreKnown = stockSplitRepository.findByInstrument_IdOrderBySplitDateAsc(instrument.getId()).stream()
                .allMatch(split -> kept.stream().anyMatch(other -> isSameSplit(split, other)));
        if (!splitsAreKnown) {
            throw new IllegalStateException("The instrument that stays is missing a share split of the other one");
        }
    }

    //They're made when the user adds them, and everything about them is known
    private static void requireNoTreasuryBond(boolean isOne) {
        if (isOne) throw new IllegalArgumentException("Treasury bonds are added with their series, and can't be changed");
    }

    private static boolean isSameSplit(StockSplit a, StockSplit b) {
        return a.getSplitDate().equals(b.getSplitDate())
                && a.getSharesAfter().multiply(b.getSharesBefore())
                .compareTo(b.getSharesAfter().multiply(a.getSharesBefore())) == 0;
    }

    //Always in the same order, because each account is locked until the end
    private void recalculateAccounts(UUID userId) {
        accountRepository.findByUserId(userId).stream()
                .map(InvestmentAccount::getId)
                .sorted()
                .forEach(holdingService::recalculateHoldings);
    }

    private UserInstrument findOrCreateChoice(UUID userId, Instrument instrument) {
        return userInstrumentRepository.findByUserIdAndInstrument_Id(userId, instrument.getId()).orElseGet(() -> {
            UserInstrument choice = new UserInstrument();
            choice.setUserId(userId);
            choice.setInstrument(instrument);
            return choice;
        });
    }

    private Instrument findTraded(UUID userId, UUID instrumentId) {
        return instrumentRepository.findTradedBy(userId).stream()
                .filter(instrument -> instrument.getId().equals(instrumentId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Instrument Not Found: " + instrumentId));
    }

    private UserInstrumentResponseDTO getOne(UUID userId, UUID instrumentId) {
        return getAll(userId).stream()
                .filter(instrument -> instrument.getId().equals(instrumentId.toString()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Instrument Not Found: " + instrumentId));
    }

    private Map<UUID, UserInstrument> findChoices(UUID userId) {
        Map<UUID, UserInstrument> choices = new HashMap<>();
        userInstrumentRepository.findByUserId(userId)
                .forEach(choice -> choices.put(choice.getInstrument().getId(), choice));
        return choices;
    }

    private UserInstrumentResponseDTO toResponseDTO(Instrument instrument, List<Instrument> all,
                                                    Map<UUID, UserInstrument> choices, Set<UUID> onOki) {
        //Once the user confirmed both without merging them, the answer was no
        Map<Boolean, List<Instrument>> alike = all.stream()
                .filter(other -> mayBeTheSame(instrument, other))
                .collect(Collectors.partitioningBy(other -> details(instrument, choices).confirmed()
                        && details(other, choices).confirmed()));
        List<Instrument> merged = choices.values().stream()
                .filter(choice -> choice.getMergedInto() != null
                        && choice.getMergedInto().getId().equals(instrument.getId()))
                .map(UserInstrument::getInstrument)
                .toList();
        return mapper.toResponseDTO(instrument, details(instrument, choices), onOki.contains(instrument.getId()),
                alike.get(false), alike.get(true), merged);
    }

    //Names can't be compared, because brokers write them too differently
    private static boolean mayBeTheSame(Instrument a, Instrument b) {
        if (a.getId().equals(b.getId()) || a.getIsin() != null && b.getIsin() != null) return false;
        //Bonds of one series bought on different days share a name on purpose
        if (isTreasuryBond(a) || isTreasuryBond(b)) return false;
        Set<String> tickers = plainTickers(a);
        return plainTickers(b).stream().anyMatch(tickers::contains);
    }

    private static boolean isTreasuryBond(Instrument instrument) {
        return instrument.getInstrumentType() == InstrumentType.TREASURY_BOND;
    }

    private static InstrumentDetails details(Instrument instrument, Map<UUID, UserInstrument> choices) {
        return InstrumentDetails.of(instrument, choices.get(instrument.getId()));
    }

    //AAPL.US at XTB is AAPL at Trading 212
    private static Set<String> plainTickers(Instrument instrument) {
        return instrument.getListings().stream()
                .map(Listing::getTicker)
                .filter(Objects::nonNull)
                .map(ticker -> ticker.split("\\.")[0].toUpperCase(Locale.ROOT))
                .collect(Collectors.toSet());
    }
}
