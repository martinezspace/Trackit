package com.trackit.socialservice.service;

import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.model.Block;
import com.trackit.socialservice.model.Follow;
import com.trackit.socialservice.model.FollowStatus;
import com.trackit.socialservice.repository.BlockRepository;
import com.trackit.socialservice.repository.FollowRepository;
import com.trackit.socialservice.repository.PartnershipRepository;
import com.trackit.socialservice.repository.ProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

/**
 * Following needs the other person's approval. Answering, unfollowing and removing a follower take effect at once.
 * Blocking ends follows both ways and hides each person from the other. Doing something twice changes nothing.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class FollowService {

    static final String NO_PROFILE = "Make your profile first";

    private final ProfileRepository profileRepository;
    private final FollowRepository followRepository;
    private final BlockRepository blockRepository;
    private final PartnershipRepository partnershipRepository;
    private final Clock clock;

    public void follow(UUID userId, UUID otherId) {
        requireProfile(userId);
        if (userId.equals(otherId)) throw new IllegalArgumentException("You can't follow yourself");
        if (!profileRepository.existsById(otherId) || blockRepository.existsBetween(userId, otherId)) {
            throw new ResourceNotFoundException(PeopleService.NOT_FOUND);
        }
        Follow.Key key = new Follow.Key(userId, otherId);
        if (!followRepository.existsById(key)) {
            followRepository.save(Follow.requested(userId, otherId, now()));
        }
    }

    //Unfollows, or withdraws a request that wasn't answered yet
    public void unfollow(UUID userId, UUID otherId) {
        followRepository.deleteById(new Follow.Key(userId, otherId));
    }

    public void accept(UUID userId, UUID followerId) {
        Follow follow = followRepository.findById(new Follow.Key(followerId, userId))
                .orElseThrow(() -> new ResourceNotFoundException("That request is gone"));
        if (follow.isAccepted()) return;
        follow.setStatus(FollowStatus.ACCEPTED);
        follow.setAcceptedAt(now());
    }

    //Only a request: someone who already follows is removed instead
    public void decline(UUID userId, UUID followerId) {
        followRepository.findById(new Follow.Key(followerId, userId))
                .filter(follow -> !follow.isAccepted())
                .ifPresent(followRepository::delete);
    }

    public void removeFollower(UUID userId, UUID followerId) {
        followRepository.deleteById(new Follow.Key(followerId, userId));
    }

    //Someone who already blocked the user can be blocked back, so that unblocking on one side doesn't undo both
    public void block(UUID userId, UUID otherId) {
        requireProfile(userId);
        if (userId.equals(otherId)) throw new IllegalArgumentException("You can't block yourself");
        if (!profileRepository.existsById(otherId)) throw new ResourceNotFoundException(PeopleService.NOT_FOUND);
        //So that an invitation sent or accepted right now can't outlive the block
        profileRepository.lock(Set.of(userId, otherId));
        partnershipRepository.deleteBetween(userId, otherId);
        followRepository.deleteById(new Follow.Key(userId, otherId));
        followRepository.deleteById(new Follow.Key(otherId, userId));
        if (!blockRepository.existsById(new Block.Key(userId, otherId))) {
            blockRepository.save(new Block(userId, otherId, now()));
        }
    }

    //They can be found again, but nobody follows anybody until they ask again
    public void unblock(UUID userId, UUID otherId) {
        blockRepository.deleteById(new Block.Key(userId, otherId));
    }

    private void requireProfile(UUID userId) {
        if (!profileRepository.existsById(userId)) throw new IllegalStateException(NO_PROFILE);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
