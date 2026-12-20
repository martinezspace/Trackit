package com.trackit.investmentservice.service;

import com.trackit.investmentservice.dto.PortfolioTransactionResponseDTO;
import com.trackit.investmentservice.model.Instrument;
import com.trackit.investmentservice.model.InvestmentTransaction;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static com.trackit.investmentservice.service.Amounts.money;
import static com.trackit.investmentservice.service.Amounts.plain;

//Everything that happened on the chosen accounts, also with shares that were sold since
@Service
@RequiredArgsConstructor
public class PortfolioTransactionService {

    private final AccountHistoryLoader accountHistoryLoader;
    private final Clock clock;

    private record Entry(AccountHistory account, InvestmentTransaction transaction) {}

    //No accounts means all of them, closed ones too. from and to can be null. Like everywhere else, the first day itself doesn't count.
    @Transactional(readOnly = true)
    public List<PortfolioTransactionResponseDTO> getTransactions(UUID userId, Collection<UUID> accountIds,
                                                                 LocalDate from, LocalDate to, String currency) {
        LocalDate end = Period.end(from, to, LocalDate.now(clock));
        return accountHistoryLoader.load(userId, accountIds, currency).stream()
                .flatMap(account -> account
                        .transactions(null, date -> (from == null || date.isAfter(from)) && !date.isAfter(end))
                        .map(transaction -> new Entry(account, transaction)))
                .sorted(Comparator.comparing(Entry::transaction, AccountHistory.NEWEST_FIRST)
                        //Only to get the same order every time
                        .thenComparing(entry -> entry.transaction().getId()))
                .map(entry -> toDTO(entry.account(), entry.transaction()))
                .toList();
    }

    private static PortfolioTransactionResponseDTO toDTO(AccountHistory account, InvestmentTransaction transaction) {
        PortfolioTransactionResponseDTO response = new PortfolioTransactionResponseDTO();
        response.setId(transaction.getId().toString());
        response.setAccountId(account.account().getId().toString());
        response.setType(transaction.getTransactionType().name());
        response.setDate(transaction.getTransactionDate().toString());
        Instrument instrument = transaction.getInstrument();
        if (instrument != null) {
            response.setInstrumentId(instrument.getId().toString());
            response.setInstrumentName(instrument.getName());
            response.setTicker(instrument.getTicker());
        }
        response.setQuantity(transaction.getQuantity() == null ? null : plain(transaction.getQuantity()));
        response.setPrice(transaction.getPrice() == null ? null : plain(transaction.getPrice()));
        response.setPriceCurrency(transaction.getPriceCurrency());
        response.setAmount(money(transaction.getAmount()));
        response.setCurrency(transaction.getCurrency());
        response.setConvertedAmount(account.history().rates().convertTrade(transaction.getAmount(),
                transaction.getCurrency(), account.currency(), transaction.getTransactionDate())
                .map(Amounts::money).orElse(null));
        return response;
    }
}
