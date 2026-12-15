package com.trackit.analyticsservice.client;

import com.trackit.analyticsservice.dto.client.investment.DailyValueDTO;
import com.trackit.analyticsservice.dto.client.investment.HoldingDTO;
import com.trackit.analyticsservice.dto.client.investment.InvestmentAccountDTO;
import com.trackit.analyticsservice.dto.client.investment.InvestmentTransactionDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class InvestmentServiceClient {

    // Field name matches bean name — Spring resolves the correct RestClient without @Qualifier
    private final RestClient investmentRestClient;

    public List<InvestmentAccountDTO> getInvestmentAccounts(UUID userId) {
        return investmentRestClient.get()
                .uri("/api/investment-accounts")
                .header("X-User-Id", userId.toString())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    // Oldest first. Empty for an account without transactions since that day.
    public List<DailyValueDTO> getDailyValues(UUID accountId, UUID userId, LocalDate from) {
        return investmentRestClient.get()
                .uri("/api/account-history?accountId={accountId}&from={from}", accountId, from)
                .header("X-User-Id", userId.toString())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    public List<HoldingDTO> getHoldings(UUID accountId, UUID userId) {
        return investmentRestClient.get()
                .uri("/api/holdings?accountId={accountId}", accountId)
                .header("X-User-Id", userId.toString())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    public List<InvestmentTransactionDTO> getInvestmentTransactions(UUID accountId, UUID userId) {
        return investmentRestClient.get()
                .uri("/api/transactions?accountId={accountId}", accountId)
                .header("X-User-Id", userId.toString())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }
}