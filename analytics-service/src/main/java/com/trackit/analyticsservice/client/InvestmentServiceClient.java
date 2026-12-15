package com.trackit.analyticsservice.client;

import com.trackit.analyticsservice.dto.client.investment.DailyValueDTO;
import com.trackit.analyticsservice.dto.client.investment.FxRateDTO;
import com.trackit.analyticsservice.dto.client.investment.HoldingDTO;
import com.trackit.analyticsservice.dto.client.investment.InvestmentAccountDTO;
import com.trackit.analyticsservice.dto.client.investment.InvestmentFlowDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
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

    @Value("${services.investment.internal-key}")
    private String internalKey;

    public List<InvestmentAccountDTO> getInvestmentAccounts(UUID userId) {
        return investmentRestClient.get()
                .uri("/api/investment-accounts")
                .header("X-User-Id", userId.toString())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    // The whole history, oldest first. Empty for an account without transactions.
    public List<DailyValueDTO> getDailyValues(UUID accountId, UUID userId) {
        return investmentRestClient.get()
                .uri("/api/account-history?accountId={accountId}", accountId)
                .header("X-User-Id", userId.toString())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    // Every NBP rate needed to convert amounts since this date
    public List<FxRateDTO> getFxRates(LocalDate since) {
        return investmentRestClient.get()
                .uri("/api/fx-rates?since={since}", since)
                .header("X-Internal-Key", internalKey)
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

    // Only days on which something happened, oldest first
    public List<InvestmentFlowDTO> getFlows(UUID accountId, UUID userId) {
        return investmentRestClient.get()
                .uri("/api/account-flows?accountId={accountId}", accountId)
                .header("X-User-Id", userId.toString())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }
}
