package com.trackit.socialservice.service;

import com.trackit.socialservice.client.OwnerDataClient;
import com.trackit.socialservice.dto.HouseholdAccountDTO;
import com.trackit.socialservice.dto.HouseholdSharingDTO;
import com.trackit.socialservice.dto.client.AccountDTO;
import com.trackit.socialservice.dto.client.BankAccountDTO;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.model.HouseholdLevel;
import com.trackit.socialservice.model.HouseholdSharing;
import com.trackit.socialservice.repository.HouseholdSharingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * What someone lets their partner see. Only their own open accounts can be shared, as the services that keep them
 * say. Taking something back asks nobody, so it always works.
 */
@Component
@RequiredArgsConstructor
class HouseholdChoices {

    private final HouseholdSharingRepository sharingRepository;
    private final OwnerDataClient owners;

    //Choices that may be saved
    record Checked(boolean followerView, Map<UUID, HouseholdLevel> accounts) {}

    HouseholdSharing of(UUID partnershipId, UUID userId) {
        return sharingRepository.findById(new HouseholdSharing.Key(partnershipId, userId))
                .orElseGet(() -> new HouseholdSharing(partnershipId, userId));
    }

    HouseholdSharingDTO shown(UUID partnershipId, UUID userId) {
        HouseholdSharing sharing = of(partnershipId, userId);
        return new HouseholdSharingDTO(sharing.isFollowerView(), sharing.getAccounts().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new HouseholdAccountDTO(entry.getKey(), entry.getValue())).toList());
    }

    //Asks the other services, so before anything is locked. Accounts already shared were checked back then.
    Checked check(UUID userId, HouseholdSharingDTO request, Map<UUID, HouseholdLevel> already) {
        if (request == null) return new Checked(false, Map.of());
        Map<UUID, HouseholdLevel> chosen = new HashMap<>();
        for (HouseholdAccountDTO account : request.accounts() == null ? List.<HouseholdAccountDTO>of()
                : request.accounts()) {
            if (account == null || account.accountId() == null || account.level() == null) {
                throw new IllegalArgumentException("Choose how much of each account to share");
            }
            chosen.put(account.accountId(), account.level());
        }
        Set<UUID> investments = added(chosen, already, level -> !level.isBank());
        Set<UUID> banks = added(chosen, already, HouseholdLevel::isBank);
        try {
            if (!investments.isEmpty()) {
                allOpen(investments, owners.accounts(userId).stream().filter(AccountDTO::active)
                        .map(AccountDTO::id).toList());
            }
            if (!banks.isEmpty()) {
                allOpen(banks, owners.bankAccounts(userId).stream().filter(BankAccountDTO::active)
                        .map(BankAccountDTO::id).toList());
            }
        } catch (RestClientException e) {
            throw new IllegalStateException(ProfileService.UNREADABLE);
        }
        return new Checked(request.followerView(), chosen);
    }

    void save(UUID partnershipId, UUID userId, Checked chosen) {
        HouseholdSharing sharing = of(partnershipId, userId);
        sharing.setFollowerView(chosen.followerView());
        sharing.shareOnly(chosen.accounts());
        sharingRepository.save(sharing);
    }

    private static Set<UUID> added(Map<UUID, HouseholdLevel> chosen, Map<UUID, HouseholdLevel> already,
                                   Predicate<HouseholdLevel> kind) {
        return chosen.entrySet().stream().filter(entry -> kind.test(entry.getValue()))
                .filter(entry -> !already.containsKey(entry.getKey()) || !kind.test(already.get(entry.getKey())))
                .map(Map.Entry::getKey).collect(Collectors.toSet());
    }

    private static void allOpen(Set<UUID> wanted, Collection<UUID> open) {
        if (!open.containsAll(wanted)) throw new ResourceNotFoundException(ProfileService.NO_ACCOUNT);
    }
}
