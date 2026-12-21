package com.trackit.socialservice.service;

import com.trackit.socialservice.dto.HouseholdResponseDTO;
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

    private final ProfileRepository profileRepository;
    private final PartnershipRepository partnershipRepository;
    private final BlockRepository blockRepository;
    private final PeopleService peopleService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public HouseholdResponseDTO household(UUID userId) {
        List<Partnership> all = partnershipRepository.involving(userId);
        Map<UUID, PersonResponseDTO> people = peopleService.seenBy(userId,
                all.stream().map(each -> each.otherThan(userId)).collect(Collectors.toSet()));
        Optional<Partnership> active = all.stream().filter(Partnership::isAccepted).findFirst();
        return new HouseholdResponseDTO(
                active.map(each -> people.get(each.otherThan(userId))).orElse(null),
                active.map(each -> each.getAcceptedAt().toLocalDate().toString()).orElse(null),
                all.stream().filter(each -> !each.isAccepted() && each.getInviterId().equals(userId)).findFirst()
                        .map(each -> people.get(each.getInviteeId())).orElse(null),
                all.stream().filter(each -> !each.isAccepted() && each.getInviteeId().equals(userId))
                        .map(each -> people.get(each.getInviterId())).filter(Objects::nonNull).toList());
    }

    /**
     * Invites someone, who has to accept. That they already have a partner isn't said, because it's theirs to tell:
     * the invitation just waits.
     */
    public void invite(UUID userId, UUID otherId) {
        if (userId.equals(otherId)) throw new IllegalArgumentException("You can't invite yourself");
        Set<UUID> found = lock(userId, otherId);
        if (!found.contains(userId)) throw new IllegalStateException(FollowService.NO_PROFILE);
        if (!found.contains(otherId) || blockRepository.existsBetween(userId, otherId)) {
            throw new ResourceNotFoundException(PeopleService.NOT_FOUND);
        }
        Optional<Partnership> existing = partnershipRepository.between(userId, otherId);
        if (existing.isPresent()) {
            if (existing.get().isAccepted() || existing.get().getInviterId().equals(userId)) return;
            throw new IllegalStateException(INVITED_YOU);
        }
        if (partnershipRepository.activeOf(userId).isPresent()) throw new IllegalStateException(HAS_PARTNER);
        if (partnershipRepository.existsByInviterIdAndAcceptedAtIsNull(userId)) {
            throw new IllegalStateException(INVITED_SOMEONE);
        }
        partnershipRepository.save(Partnership.invitation(userId, otherId, LocalDateTime.now(clock)));
    }

    //The user's own invitation to somebody else is withdrawn with it, or accepting that one would make a second partner
    public void accept(UUID userId, UUID inviterId) {
        lock(userId, inviterId);
        partnershipRepository.between(userId, inviterId)
                .filter(found -> found.isAccepted() || found.getInviterId().equals(inviterId))
                .orElseThrow(() -> new ResourceNotFoundException(GONE));
        Optional<Partnership> active = partnershipRepository.activeOf(userId);
        if (active.isPresent()) {
            if (active.get().otherThan(userId).equals(inviterId)) return;
            throw new IllegalStateException(HAS_PARTNER);
        }
        partnershipRepository.withdrawInvitationOf(userId);
        partnershipRepository.between(userId, inviterId).orElseThrow(() -> new ResourceNotFoundException(GONE))
                .accept(LocalDateTime.now(clock));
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
