package com.trackit.socialservice.service;

import com.trackit.socialservice.model.Follow;
import com.trackit.socialservice.repository.FollowRepository;
import com.trackit.socialservice.repository.HouseholdSharingRepository;
import com.trackit.socialservice.repository.PartnershipRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Who sees what someone shares with their followers: they, the followers they accepted, and their partner if they let
 * them (HouseholdSharing). Blocking ends both, so neither has to be checked with it. CommentRepository.toldTo asks the
 * same in its query.
 */
@Component
@RequiredArgsConstructor
class Audience {

    private final FollowRepository followRepository;
    private final PartnershipRepository partnershipRepository;
    private final HouseholdSharingRepository householdSharingRepository;

    boolean sees(UUID viewerId, UUID ownerId) {
        return viewerId.equals(ownerId)
                || followRepository.findById(new Follow.Key(viewerId, ownerId)).map(Follow::isAccepted).orElse(false)
                || householdSharingRepository.showsFollowerView(ownerId, viewerId);
    }

    //Everyone whose posts the user sees, with the user
    Set<UUID> seenBy(UUID viewerId) {
        Set<UUID> people = followRepository.findByFollowerId(viewerId).stream().filter(Follow::isAccepted)
                .map(Follow::getFolloweeId).collect(Collectors.toCollection(HashSet::new));
        partnershipRepository.activeOf(viewerId).map(active -> active.otherThan(viewerId))
                .filter(partner -> householdSharingRepository.showsFollowerView(partner, viewerId))
                .ifPresent(people::add);
        people.add(viewerId);
        return people;
    }
}
