package com.trackit.investmentservice.service;

import com.trackit.investmentservice.csv.ParsedFile;
import com.trackit.investmentservice.csv.ParsedFile.ListedHolding;
import com.trackit.investmentservice.csv.ParsedTransaction;
import com.trackit.investmentservice.model.BrokerFormat;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InvestmentAccount;
import com.trackit.investmentservice.model.Lot;
import com.trackit.investmentservice.model.UserInstrument;
import com.trackit.investmentservice.repository.InvestmentTransactionRepository;
import com.trackit.investmentservice.repository.LotRepository;
import com.trackit.investmentservice.repository.UserInstrumentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

//Compares what an account holds after an import with what the broker's file lists as held.
//A file TrackIt misread then shows at once, instead of as wrong numbers later.
@Service
@RequiredArgsConstructor
public class ListedHoldingsCheck {

    static final String DIFFERENT = "TrackIt holds a different number of these shares than the broker lists";
    static final String UNKNOWN_SHARE = "The broker lists shares that TrackIt has no record of";

    //Brokers give share counts with at most 4 decimals
    private static final BigDecimal TOLERANCE = new BigDecimal("0.0001");

    //The share is null when TrackIt doesn't know it. The row is in the broker's list, or 0 when it isn't listed.
    public record Mismatch(int rowNumber, Instrument instrument, String reason) {}

    private final InstrumentMatcher instrumentMatcher;
    private final LotRepository lotRepository;
    private final InvestmentTransactionRepository transactionRepository;
    private final UserInstrumentRepository userInstrumentRepository;

    //Call it after the account's holdings were recalculated
    @Transactional(readOnly = true)
    public Optional<List<Mismatch>> check(InvestmentAccount account, ParsedFile file, BrokerFormat source) {
        List<ListedHolding> listed = file.getListedHoldings();
        if (listed == null || !isNewest(account, file)) return Optional.empty();

        Map<UUID, Instrument> merges = userInstrumentRepository.findByUserIdAndMergedIntoIsNotNull(account.getUserId())
                .stream()
                .collect(Collectors.toMap(choice -> choice.getInstrument().getId(), UserInstrument::getMergedInto));

        List<Mismatch> mismatches = new ArrayList<>();
        Map<UUID, Instrument> instruments = new HashMap<>();
        Map<UUID, BigDecimal> listedQuantities = new HashMap<>();
        Map<UUID, Integer> listedRows = new HashMap<>();
        for (ListedHolding holding : listed) {
            Optional<Instrument> found = instrumentMatcher.findKnown(holding.isin(), holding.ticker(), source)
                    .map(instrument -> merges.getOrDefault(instrument.getId(), instrument));
            if (found.isEmpty()) {
                mismatches.add(new Mismatch(holding.rowNumber(), null, UNKNOWN_SHARE));
                continue;
            }
            UUID id = found.get().getId();
            instruments.put(id, found.get());
            listedQuantities.merge(id, holding.quantity(), BigDecimal::add);
            listedRows.putIfAbsent(id, holding.rowNumber());
        }

        Map<UUID, BigDecimal> held = new HashMap<>();
        for (Lot lot : lotRepository.findByAccount_IdOrderByOpenedOnAsc(account.getId())) {
            if (lot.getRemaining().signum() == 0) continue;
            instruments.putIfAbsent(lot.getInstrument().getId(), lot.getInstrument());
            held.merge(lot.getInstrument().getId(), lot.getRemaining(), BigDecimal::add);
        }

        Set<UUID> all = new HashSet<>(listedQuantities.keySet());
        all.addAll(held.keySet());
        all.stream()
                .filter(id -> differ(listedQuantities.get(id), held.get(id)))
                .map(id -> new Mismatch(listedRows.getOrDefault(id, 0), instruments.get(id), DIFFERENT))
                .sorted(Comparator.comparing(mismatch -> mismatch.instrument().getName()))
                .forEach(mismatches::add);
        return Optional.of(mismatches);
    }

    //An older file lists what was held back then, so it can only be compared when nothing newer is known
    private boolean isNewest(InvestmentAccount account, ParsedFile file) {
        Optional<LocalDate> fileEnd = file.getTransactions().stream()
                .map(ParsedTransaction::getTransactionDate)
                .max(Comparator.naturalOrder());
        if (fileEnd.isEmpty()) return false;
        return transactionRepository.findLastDate(account.getId())
                .map(accountEnd -> !accountEnd.isAfter(fileEnd.get()))
                .orElse(true);
    }

    private static boolean differ(BigDecimal listed, BigDecimal held) {
        BigDecimal difference = (listed == null ? BigDecimal.ZERO : listed)
                .subtract(held == null ? BigDecimal.ZERO : held);
        return difference.abs().compareTo(TOLERANCE) >= 0;
    }
}
