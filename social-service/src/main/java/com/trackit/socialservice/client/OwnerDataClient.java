package com.trackit.socialservice.client;

import com.trackit.socialservice.dto.client.BankBalancesDTO;
import com.trackit.socialservice.dto.client.BankSummaryDTO;
import com.trackit.socialservice.dto.client.PortfolioDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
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
        return investmentRestClient.get()
                .uri(uri -> uri.path("/api/portfolio")
                        .queryParamIfPresent("from", java.util.Optional.ofNullable(from))
                        .queryParamIfPresent("to", java.util.Optional.ofNullable(to))
                        .queryParam("currency", currency)
                        .build())
                .header("X-User-Id", ownerId.toString())
                .retrieve()
                .body(PortfolioDTO.class);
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
}
