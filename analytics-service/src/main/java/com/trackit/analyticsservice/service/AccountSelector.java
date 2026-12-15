package com.trackit.analyticsservice.service;

import com.trackit.analyticsservice.dto.response.AccountResponseDTO;
import com.trackit.analyticsservice.exception.ResourceNotFoundException;
import com.trackit.analyticsservice.model.Account;
import com.trackit.analyticsservice.model.AccountSource;
import com.trackit.analyticsservice.model.AccountSummary;
import com.trackit.analyticsservice.repository.AccountRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

// Finds the accounts a chart covers, and checks that they belong to the user
@Component
@RequiredArgsConstructor
public class AccountSelector {

    private final AccountRepository accountRepository;

    // No accountIds means all of them
    public List<AccountSummary> select(UUID userId, Set<UUID> accountIds) {
        List<AccountSummary> accounts = accountRepository.find(userId);
        if (accountIds == null || accountIds.isEmpty()) return accounts;

        List<AccountSummary> chosen = accounts.stream()
                .filter(summary -> accountIds.contains(summary.account().id()))
                .toList();
        if (chosen.size() < accountIds.size()) throw new ResourceNotFoundException("Account not found");
        return chosen;
    }

    public List<AccountSummary> select(UUID userId, Set<UUID> accountIds, AccountSource source) {
        return select(userId, accountIds).stream()
                .filter(summary -> summary.account().source() == source)
                .toList();
    }

    static List<UUID> ids(List<AccountSummary> accounts) {
        return accounts.stream().map(summary -> summary.account().id()).toList();
    }

    static List<AccountResponseDTO> toResponseDTOs(List<AccountSummary> accounts) {
        return accounts.stream().map(AccountSelector::toResponseDTO).toList();
    }

    private static AccountResponseDTO toResponseDTO(AccountSummary summary) {
        Account account = summary.account();
        AccountResponseDTO response = new AccountResponseDTO();
        response.setId(account.id().toString());
        response.setName(account.name());
        response.setSource(account.source().name());
        response.setType(account.type());
        response.setCurrency(account.currency());
        response.setClosed(account.closed());
        response.setFirstDate(Objects.toString(summary.firstDate(), null));
        response.setLastDate(Objects.toString(summary.lastDate(), null));
        response.setLatestValue(summary.latestValue() == null ? null : summary.latestValue().toPlainString());
        return response;
    }
}
