package com.trackit.analyticsservice.client;

import com.trackit.analyticsservice.dto.client.bank.BankAccountDTO;
import com.trackit.analyticsservice.dto.client.bank.DailyBalanceDTO;
import com.trackit.analyticsservice.dto.client.bank.BankTransactionDTO;
import com.trackit.analyticsservice.dto.client.bank.PagedResponseDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class BankAccountServiceClient {

    // Field name matches bean name — Spring resolves the correct RestClient without @Qualifier
    private final RestClient bankAccountRestClient;

    public List<BankAccountDTO> getBankAccounts(UUID userId) {
        return bankAccountRestClient.get()
                .uri("/api/bank-accounts")
                .header("X-User-Id", userId.toString())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    // Oldest first. Empty if the bank never gave a balance.
    public List<DailyBalanceDTO> getDailyBalances(UUID accountId, UUID userId) {
        return bankAccountRestClient.get()
                .uri("/api/bank-accounts/{id}/daily-balances", accountId)
                .header("X-User-Id", userId.toString())
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});
    }

    // Fetches every page, bank-account-service caps them at 200
    public List<BankTransactionDTO> getTransactions(UUID accountId, UUID userId) {
        List<BankTransactionDTO> all = new ArrayList<>();
        int page = 0;
        boolean last = false;

        while (!last) {
            int currentPage = page;
            PagedResponseDTO<BankTransactionDTO> response = bankAccountRestClient.get()
                    .uri(u -> u.path("/api/transactions")
                            .queryParam("accountId", accountId)
                            .queryParam("size", 200)
                            .queryParam("page", currentPage)
                            .build())
                    .header("X-User-Id", userId.toString())
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            // Stopping here would save half the transactions as if they were all
            if (response == null || response.getContent() == null) {
                throw new RestClientException("Transaction page " + page + " is empty");
            }
            all.addAll(response.getContent());
            last = response.isLast();
            page++;
        }

        return all;
    }
}