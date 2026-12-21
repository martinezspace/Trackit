package com.trackit.socialservice.service;

import com.trackit.socialservice.client.OwnerDataClient;
import com.trackit.socialservice.dto.HouseholdOwner;
import com.trackit.socialservice.dto.client.AccountDTO;
import com.trackit.socialservice.dto.client.BankAccountDTO;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.exception.UnavailableException;
import com.trackit.socialservice.model.HouseholdLevel;
import com.trackit.socialservice.model.Partnership;
import com.trackit.socialservice.repository.PartnershipRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Which accounts two partners share with each other right now: chosen by their owner, and still theirs and open. This
 * is the one place that says so, and it's asked on every request, so ending or taking something back holds at once.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class HouseholdAccounts {

    static final String UNREADABLE = "What you share can't be read right now. Try again in a moment.";

    private final PartnershipRepository partnershipRepository;
    private final HouseholdChoices choices;
    private final OwnerDataClient owners;

    //Accounts to ask for as the person who has them
    record Investments(HouseholdOwner owner, UUID userId, List<AccountDTO> accounts) {
        List<UUID> ids() {
            return accounts.stream().map(AccountDTO::id).toList();
        }
    }

    record Banks(HouseholdOwner owner, UUID userId, List<BankAccountDTO> accounts) {
        List<UUID> ids() {
            return accounts.stream().map(BankAccountDTO::id).toList();
        }
    }

    private record Side(HouseholdOwner owner, UUID userId, Map<UUID, HouseholdLevel> shared) {}

    //Only those with any
    List<Investments> investments(UUID viewerId) {
        List<Investments> found = new ArrayList<>();
        for (Side side : sides(viewerId)) {
            if (!side.shared().containsValue(HouseholdLevel.HOLDINGS)) continue;
            List<AccountDTO> open = ask("Investment accounts", () -> owners.accounts(side.userId())).stream()
                    .filter(AccountDTO::active)
                    .filter(account -> side.shared().get(account.id()) == HouseholdLevel.HOLDINGS).toList();
            if (!open.isEmpty()) found.add(new Investments(side.owner(), side.userId(), open));
        }
        return found;
    }

    List<Banks> balances(UUID viewerId) {
        return banks(viewerId, false);
    }

    List<Banks> payments(UUID viewerId) {
        return banks(viewerId, true);
    }

    /**
     * A bank account both people have connected and shared is one account, so it's read once, as JOINT. The user's own
     * copy is used when it can be, which tells them nothing they don't have.
     */
    private List<Banks> banks(UUID viewerId, boolean withPayments) {
        List<Side> sides = sides(viewerId);
        List<BankAccountDTO> mine = openBanks(sides.get(0));
        List<BankAccountDTO> theirs = openBanks(sides.get(1));
        Set<String> both = numbers(mine);
        both.retainAll(numbers(theirs));

        Side me = sides.get(0);
        Side partner = sides.get(1);
        List<BankAccountDTO> myJoint = mine.stream().filter(account -> both.contains(number(account)))
                .filter(account -> reaches(me, account, withPayments)).toList();
        Set<String> read = numbers(myJoint);
        List<BankAccountDTO> theirJoint = theirs.stream().filter(account -> both.contains(number(account)))
                .filter(account -> !read.contains(number(account)))
                .filter(account -> reaches(partner, account, withPayments)).toList();
        return List.of(
                        new Banks(HouseholdOwner.ME, me.userId(), alone(me, mine, both, withPayments)),
                        new Banks(HouseholdOwner.PARTNER, partner.userId(), alone(partner, theirs, both, withPayments)),
                        new Banks(HouseholdOwner.JOINT, me.userId(), myJoint),
                        new Banks(HouseholdOwner.JOINT, partner.userId(), theirJoint))
                .stream().filter(banks -> !banks.accounts().isEmpty()).toList();
    }

    private static List<BankAccountDTO> alone(Side side, List<BankAccountDTO> accounts, Set<String> both,
                                              boolean withPayments) {
        return accounts.stream().filter(account -> !both.contains(number(account)))
                .filter(account -> reaches(side, account, withPayments)).toList();
    }

    private static boolean reaches(Side side, BankAccountDTO account, boolean withPayments) {
        return !withPayments || side.shared().get(account.id()) == HouseholdLevel.PAYMENTS;
    }

    private List<BankAccountDTO> openBanks(Side side) {
        if (side.shared().values().stream().noneMatch(HouseholdLevel::isBank)) return List.of();
        return ask("Bank accounts", () -> owners.bankAccounts(side.userId())).stream()
                .filter(BankAccountDTO::active)
                .filter(account -> side.shared().containsKey(account.id())
                        && side.shared().get(account.id()).isBank())
                .toList();
    }

    //The user's side first
    private List<Side> sides(UUID viewerId) {
        Partnership active = partnershipRepository.activeOf(viewerId)
                .orElseThrow(() -> new ResourceNotFoundException(PartnerService.NO_HOUSEHOLD));
        UUID partnerId = active.otherThan(viewerId);
        return List.of(
                new Side(HouseholdOwner.ME, viewerId, choices.of(active.getId(), viewerId).getAccounts()),
                new Side(HouseholdOwner.PARTNER, partnerId, choices.of(active.getId(), partnerId).getAccounts()));
    }

    private static Set<String> numbers(List<BankAccountDTO> accounts) {
        return accounts.stream().map(HouseholdAccounts::number).filter(number -> !number.isEmpty())
                .collect(Collectors.toCollection(HashSet::new));
    }

    //Empty when the bank gave none, which is never the same as another's
    private static String number(BankAccountDTO account) {
        return account.iban() == null ? "" : account.iban().replaceAll("\\s", "").toUpperCase(Locale.ROOT)
                .replaceFirst("^[A-Z]{2}", "");
    }

    //Part of a household's numbers would be wrong ones, so a service that can't answer means there are none
    static <T> T ask(String what, Supplier<T> request) {
        T answer;
        try {
            answer = request.get();
        } catch (RestClientException e) {
            log.warn("{} couldn't be read for a household: {}", what, e.getClass().getSimpleName());
            throw new UnavailableException(UNREADABLE);
        }
        if (answer == null) throw new UnavailableException(UNREADABLE);
        return answer;
    }
}
