package com.trackit.socialservice.service;

import com.trackit.socialservice.dto.FollowState;
import com.trackit.socialservice.dto.PartnerState;
import com.trackit.socialservice.dto.PersonPageResponseDTO;
import com.trackit.socialservice.dto.PersonResponseDTO;
import com.trackit.socialservice.dto.SuggestionResponseDTO;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.model.Block;
import com.trackit.socialservice.model.Follow;
import com.trackit.socialservice.model.FollowStatus;
import com.trackit.socialservice.model.Partnership;
import com.trackit.socialservice.model.Profile;
import com.trackit.socialservice.repository.BlockRepository;
import com.trackit.socialservice.repository.FollowRepository;
import com.trackit.socialservice.repository.PartnershipRepository;
import com.trackit.socialservice.repository.ProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

//Other people as the user sees them: found by name, on their page, and in the user's lists
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PeopleService {

    static final String NOT_FOUND = "That person can't be found";
    //Enough to pick from. A longer list means the text should be longer.
    private static final int MOST_FOUND = 20;
    private static final int SHORTEST_SEARCH = 2;

    private final ProfileRepository profileRepository;
    private final FollowRepository followRepository;
    private final BlockRepository blockRepository;
    private final PartnershipRepository partnershipRepository;
    private final Audience audience;

    //Handles that start with the text and names that contain it. Anyone blocked either way is left out.
    public List<PersonResponseDTO> search(UUID userId, String query) {
        String text = query == null ? "" : query.strip().replaceFirst("^@", "").toLowerCase(Locale.ROOT);
        if (text.length() < SHORTEST_SEARCH) return List.of();
        String escaped = text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return asSeenBy(userId, profileRepository.search(userId, escaped, Limit.of(MOST_FOUND)));
    }

    //Someone blocked either way can't be found, as if they didn't exist
    public PersonPageResponseDTO page(UUID userId, String handle) {
        Profile person = profileRepository.findByHandle(handle.toLowerCase(Locale.ROOT))
                .filter(found -> found.getUserId().equals(userId)
                        || !blockRepository.existsBetween(userId, found.getUserId()))
                .orElseThrow(() -> new ResourceNotFoundException(NOT_FOUND));
        UUID id = person.getUserId();
        return new PersonPageResponseDTO(asSeenBy(userId, List.of(person)).getFirst(),
                followRepository.countByFolloweeIdAndStatus(id, FollowStatus.ACCEPTED),
                followRepository.countByFollowerIdAndStatus(id, FollowStatus.ACCEPTED), audience.sees(userId, id));
    }

    //Accepted followers, by name
    public List<PersonResponseDTO> followers(UUID userId) {
        List<UUID> ids = followRepository.findByFolloweeIdAndStatus(userId, FollowStatus.ACCEPTED).stream()
                .map(Follow::getFollowerId).toList();
        return byName(asSeenBy(userId, profilesOf(ids)));
    }

    //Everyone the user follows or asked to follow, by name
    public List<PersonResponseDTO> following(UUID userId) {
        List<UUID> ids = followRepository.findByFollowerId(userId).stream().map(Follow::getFolloweeId).toList();
        return byName(asSeenBy(userId, profilesOf(ids)));
    }

    //Requests to follow the user that wait for an answer, the newest first
    public List<PersonResponseDTO> requests(UUID userId) {
        List<UUID> ids = followRepository.findByFolloweeIdAndStatus(userId, FollowStatus.REQUESTED).stream()
                .sorted(Comparator.comparing(Follow::getRequestedAt).reversed())
                .map(Follow::getFollowerId).toList();
        return asSeenBy(userId, profilesOf(ids));
    }

    //The people the user blocked, the latest first. Blocking ended every follow, so none is connected.
    public List<PersonResponseDTO> blocked(UUID userId) {
        List<UUID> ids = blockRepository.findByBlockerIdOrderByBlockedAtDesc(userId).stream()
                .map(Block::getBlockedId).toList();
        return asSeenBy(userId, profilesOf(ids));
    }

    /**
     * People followed by those the user follows, whom the user doesn't follow or ask to follow yet. Never based on
     * what anyone owns. The most connected first, at most 5.
     */
    public List<SuggestionResponseDTO> suggestions(UUID userId) {
        Map<UUID, Follow> mine = followRepository.findByFollowerId(userId).stream()
                .collect(Collectors.toMap(Follow::getFolloweeId, Function.identity()));
        List<UUID> followed = mine.values().stream().filter(Follow::isAccepted).map(Follow::getFolloweeId).toList();
        if (followed.isEmpty()) return List.of();
        Map<UUID, List<UUID>> followedBy = new java.util.HashMap<>();
        followRepository.findByFollowerIdInAndStatus(followed, FollowStatus.ACCEPTED).stream()
                .filter(follow -> !follow.getFolloweeId().equals(userId) && !mine.containsKey(follow.getFolloweeId()))
                .forEach(follow -> followedBy.computeIfAbsent(follow.getFolloweeId(), id -> new java.util.ArrayList<>())
                        .add(follow.getFollowerId()));
        List<UUID> ids = followedBy.entrySet().stream()
                .filter(entry -> !blockRepository.existsBetween(userId, entry.getKey()))
                .sorted(Comparator.comparing((Map.Entry<UUID, List<UUID>> entry) -> entry.getValue().size()).reversed()
                        .thenComparing(entry -> entry.getKey()))
                .limit(5).map(Map.Entry::getKey).toList();
        Map<UUID, Profile> names = profileRepository.findAllById(followed).stream()
                .collect(Collectors.toMap(Profile::getUserId, Function.identity()));
        return asSeenBy(userId, profilesOf(ids)).stream().map(person -> {
            List<UUID> by = followedBy.get(UUID.fromString(person.userId()));
            return new SuggestionResponseDTO(person, by.stream().map(names::get).filter(Objects::nonNull)
                    .map(Profile::getDisplayName).sorted(String.CASE_INSENSITIVE_ORDER).limit(2).toList(), by.size());
        }).toList();
    }

    //Each person as the user sees them, by their id
    Map<UUID, PersonResponseDTO> seenBy(UUID userId, Collection<UUID> ids) {
        return asSeenBy(userId, profileRepository.findAllById(ids)).stream()
                .collect(Collectors.toMap(person -> UUID.fromString(person.userId()), Function.identity()));
    }

    //Profiles in the order of the ids
    private List<Profile> profilesOf(List<UUID> ids) {
        Map<UUID, Profile> found = profileRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Profile::getUserId, Function.identity()));
        return ids.stream().map(found::get).filter(Objects::nonNull).toList();
    }

    //How the user is connected with each person
    private List<PersonResponseDTO> asSeenBy(UUID userId, List<Profile> people) {
        if (people.isEmpty()) return List.of();
        Map<UUID, Follow> mine = followRepository.findByFollowerId(userId).stream()
                .collect(Collectors.toMap(Follow::getFolloweeId, Function.identity()));
        Map<UUID, Follow> theirs = followRepository.findByFolloweeId(userId).stream()
                .collect(Collectors.toMap(Follow::getFollowerId, Function.identity()));
        Map<UUID, Partnership> households = partnershipRepository.involving(userId).stream()
                .collect(Collectors.toMap(household -> household.otherThan(userId), Function.identity()));
        return people.stream().map(person -> {
            Follow mineToThem = mine.get(person.getUserId());
            Follow theirsToMe = theirs.get(person.getUserId());
            FollowState following = mineToThem == null ? FollowState.NONE
                    : mineToThem.isAccepted() ? FollowState.FOLLOWING : FollowState.REQUESTED;
            return new PersonResponseDTO(person.getUserId().toString(), person.getHandle(),
                    person.getDisplayName(), person.getBio(), person.getCreatedAt().toLocalDate().toString(),
                    following.name(), theirsToMe != null && theirsToMe.isAccepted(),
                    theirsToMe != null && !theirsToMe.isAccepted(),
                    partnerState(households.get(person.getUserId()), userId).name());
        }).toList();
    }

    private static PartnerState partnerState(Partnership household, UUID userId) {
        if (household == null) return PartnerState.NONE;
        if (household.isAccepted()) return PartnerState.PARTNER;
        return household.getInviterId().equals(userId) ? PartnerState.INVITED : PartnerState.INVITED_YOU;
    }

    private static List<PersonResponseDTO> byName(List<PersonResponseDTO> people) {
        return people.stream()
                .sorted(Comparator.comparing(PersonResponseDTO::displayName, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(PersonResponseDTO::handle))
                .toList();
    }
}
