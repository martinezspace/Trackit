package com.trackit.socialservice.service;

import com.trackit.socialservice.dto.HouseholdResponseDTO;
import com.trackit.socialservice.dto.HouseholdSharingDTO;
import com.trackit.socialservice.dto.PersonResponseDTO;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.model.Partnership;
import com.trackit.socialservice.model.Profile;
import com.trackit.socialservice.repository.BlockRepository;
import com.trackit.socialservice.repository.PartnershipRepository;
import com.trackit.socialservice.repository.ProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Sharing a household: one invites, the other accepts, and either ends it at any moment. Both people's profiles are
 * locked before anything is connected, so that two things done at once can't leave someone with two partners, or
 * connected with somebody they've just blocked.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class PartnerService {

    static final String HAS_PARTNER = "You already have a partner. End that first";
    static final String INVITED_SOMEONE = "Withdraw your other invitation first";
    static final String INVITED_YOU = "They already invited you. Answer their invitation";
    static final String GONE = "That invitation is gone";
    static final String NO_HOUSEHOLD = "You don't share a household";

    private final ProfileRepository profileRepository;
    private final PartnershipRepository partnershipRepository;
    private final BlockRepository blockRepository;
    private final PeopleService peopleService;
    private final HouseholdChoices choices;
    private final Clock clock;

    @Transactional(readOnly = true)
    public HouseholdResponseDTO household(UUID userId) {
        List<Partnership> all = partnershipRepository.involving(userId);
        Map<UUID, PersonResponseDTO> people = peopleService.seenBy(userId,
                all.stream().map(each -> each.otherThan(userId)).collect(Collectors.toSet()));
        Optional<Partnership> active = all.stream().filter(Partnership::isAccepted).findFirst();
        Optional<Partnership> sent = all.stream()
                .filter(each -> !each.isAccepted() && each.getInviterId().equals(userId)).findFirst();
        return new HouseholdResponseDTO(
                active.map(each -> people.get(each.otherThan(userId))).orElse(null),
                active.map(each -> each.getAcceptedAt().toLocalDate().toString()).orElse(null),
                sent.map(each -> people.get(each.getInviteeId())).orElse(null),
                all.stream().filter(each -> !each.isAccepted() && each.getInviteeId().equals(userId))
                        .map(each -> people.get(each.getInviterId())).filter(Objects::nonNull).toList(),
                active.or(() -> sent).map(each -> choices.shown(each.getId(), userId))
                        .orElse(HouseholdSharingDTO.NOTHING));
    }

    /**
     * Invites someone, who has to accept. That they already have a partner isn't said, because it's theirs to tell:
     * the invitation just waits. What the user chose to share is saved with it, and shown only once it's accepted.
     */
    public void invite(UUID userId, UUID otherId, HouseholdSharingDTO sharing) {
        if (userId.equals(otherId)) throw new IllegalArgumentException("You can't invite yourself");
        HouseholdChoices.Checked chosen = choices.check(userId, sharing, Map.of());
        Set<UUID> found = lock(userId, otherId);
        if (!found.contains(userId)) throw new IllegalStateException(FollowService.NO_PROFILE);
        if (!found.contains(otherId) || blockRepository.existsBetween(userId, otherId)) {
            throw new ResourceNotFoundException(PeopleService.NOT_FOUND);
        }
        Optional<Partnership> existing = partnershipRepository.between(userId, otherId);
        if (existing.isPresent()) {
            if (!existing.get().isAccepted() && !existing.get().getInviterId().equals(userId)) {
                throw new IllegalStateException(INVITED_YOU);
            }
            choices.save(existing.get().getId(), userId, chosen);
            return;
        }
        if (partnershipRepository.activeOf(userId).isPresent()) throw new IllegalStateException(HAS_PARTNER);
        if (partnershipRepository.existsByInviterIdAndAcceptedAtIsNull(userId)) {
            throw new IllegalStateException(INVITED_SOMEONE);
        }
        Partnership invitation = partnershipRepository.saveAndFlush(
                Partnership.invitation(userId, otherId, LocalDateTime.now(clock)));
        choices.save(invitation.getId(), userId, chosen);
    }

    //The user's own invitation to somebody else is withdrawn with it, or accepting that one would make a second partner
    public void accept(UUID userId, UUID inviterId, HouseholdSharingDTO sharing) {
        HouseholdChoices.Checked chosen = choices.check(userId, sharing, Map.of());
        lock(userId, inviterId);
        partnershipRepository.between(userId, inviterId)
                .filter(found -> found.isAccepted() || found.getInviterId().equals(inviterId))
                .orElseThrow(() -> new ResourceNotFoundException(GONE));
        Optional<Partnership> active = partnershipRepository.activeOf(userId);
        if (active.isPresent()) {
            if (!active.get().otherThan(userId).equals(inviterId)) throw new IllegalStateException(HAS_PARTNER);
            choices.save(active.get().getId(), userId, chosen);
            return;
        }
        partnershipRepository.withdrawInvitationOf(userId);
        Partnership invitation = partnershipRepository.between(userId, inviterId)
                .orElseThrow(() -> new ResourceNotFoundException(GONE));
        invitation.accept(LocalDateTime.now(clock));
        choices.save(invitation.getId(), userId, chosen);
    }

    /**
     * Changes what the user shares with their partner, or will with someone they invited. Holds from the next
     * request on. Whom it's for is named, so that a page left open can't share something with a later partner.
     */
    public void share(UUID userId, UUID otherId, HouseholdSharingDTO sharing) {
        UUID partnershipId = partnershipRepository.between(userId, otherId)
                .filter(found -> found.isAccepted() || found.getInviterId().equals(userId))
                .orElseThrow(() -> new ResourceNotFoundException(NO_HOUSEHOLD)).getId();
        choices.save(partnershipId, userId,
                choices.check(userId, sharing, choices.of(partnershipId, userId).getAccounts()));
    }

    //Withdraws the user's invitation, or declines theirs. The other person isn't told, and a partnership stays.
    public void removeInvitation(UUID userId, UUID otherId) {
        partnershipRepository.deleteInvitationBetween(userId, otherId);
    }

    //Holds from the next request on, because everyone who may see something is looked up each time
    public void end(UUID userId) {
        partnershipRepository.endOf(userId);
    }

    private Set<UUID> lock(UUID userId, UUID otherId) {
        return profileRepository.lock(Set.of(userId, otherId)).stream().map(Profile::getUserId)
                .collect(Collectors.toSet());
    }
}
