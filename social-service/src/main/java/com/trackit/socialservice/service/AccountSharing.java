package com.trackit.socialservice.service;

import com.trackit.socialservice.client.OwnerDataClient;
import com.trackit.socialservice.dto.client.AccountDTO;
import com.trackit.socialservice.model.SharedAccount;
import com.trackit.socialservice.repository.SharedAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Which of someone's investment accounts their followers see. Only those still open count, and when investment-service
 * can't say which those are, none do: refuse when unsure.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class AccountSharing {

    private final SharedAccountRepository sharedAccountRepository;
    private final OwnerDataClient owners;

    //A shared account as followers see it named
    record Shared(UUID accountId, String accountType, String broker, String publicName) {}

    //In the order they were shared
    List<Shared> openOf(UUID ownerId) {
        List<SharedAccount> shared = sharedAccountRepository.findByUserIdOrderBySharedAt(ownerId);
        if (shared.isEmpty()) return List.of();
        List<AccountDTO> accounts;
        try {
            accounts = owners.accounts(ownerId);
        } catch (RestClientException e) {
            log.warn("Investment accounts couldn't be read for sharing: {}", e.getClass().getSimpleName());
            return List.of();
        }
        Map<UUID, AccountDTO> open = (accounts == null ? List.<AccountDTO>of() : accounts).stream()
                .filter(AccountDTO::active).collect(Collectors.toMap(AccountDTO::id, Function.identity()));
        return shared.stream().filter(each -> open.containsKey(each.getAccountId())).map(each -> {
            AccountDTO account = open.get(each.getAccountId());
            return new Shared(account.id(), account.accountType(), account.brokerName(), each.getPublicName());
        }).toList();
    }
}
