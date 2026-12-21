package com.trackit.socialservice.client;

import com.trackit.socialservice.dto.client.AccountDTO;
import com.trackit.socialservice.dto.client.BankBalancesDTO;
import com.trackit.socialservice.dto.client.BankSummaryDTO;
import com.trackit.socialservice.dto.client.PortfolioDTO;
import com.trackit.socialservice.dto.client.TradeDTO;
import org.springframework.core.ParameterizedTypeReference;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Asks the other services for someone's own data, as that person, the way analytics-service does. Only for working out
 * what they share: what comes back is never stored, logged or sent on as it is.
 */
@Component
@RequiredArgsConstructor
public class OwnerDataClient {

    private final RestClient investmentRestClient;
    private final RestClient bankAccountRestClient;

    //Every account. Without from, since the first transaction.
    public PortfolioDTO portfolio(UUID ownerId, LocalDate from, LocalDate to, String currency) {
        return portfolio(ownerId, from, to, currency, List.of());
    }

    //Only the accounts given, or every one when none are
    public PortfolioDTO portfolio(UUID ownerId, LocalDate from, LocalDate to, String currency, List<UUID> accountIds) {
        return investmentRestClient.get()
                .uri(uri -> uri.path("/api/portfolio")
                        .queryParamIfPresent("from", java.util.Optional.ofNullable(from))
                        .queryParamIfPresent("to", java.util.Optional.ofNullable(to))
                        .queryParam("currency", currency)
                        .queryParam("accountIds", accountIds.toArray())
                        .build())
                .header("X-User-Id", ownerId.toString())
                .retrieve()
                .body(PortfolioDTO.class);
    }

    //Open and closed ones
    public List<AccountDTO> accounts(UUID ownerId) {
        return investmentRestClient.get()
                .uri("/api/investment-accounts")
                .header("X-User-Id", ownerId.toString())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    public BankSummaryDTO bankSummary(UUID ownerId, LocalDate from, LocalDate to, String currency) {
        return bankAccountRestClient.get()
                .uri("/api/bank-summary?from={from}&to={to}&currency={currency}", from, to, currency)
                .header("X-User-Id", ownerId.toString())
                .retrieve()
                .body(BankSummaryDTO.class);
    }

    public BankBalancesDTO bankBalances(UUID ownerId, LocalDate from, LocalDate to, String currency) {
        return bankAccountRestClient.get()
                .uri("/api/bank-balances?from={from}&to={to}&currency={currency}", from, to, currency)
                .header("X-User-Id", ownerId.toString())
                .retrieve()
                .body(BankBalancesDTO.class);
    }

    //Buys and sales since the day, the newest first, with what they did to the portfolio in percent
    public List<TradeDTO> trades(UUID ownerId, LocalDate since) {
        return investmentRestClient.get()
                .uri("/api/portfolio/trades?since={since}", since)
                .header("X-User-Id", ownerId.toString())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }
}
