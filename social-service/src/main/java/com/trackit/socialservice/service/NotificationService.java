package com.trackit.socialservice.service;

import com.trackit.socialservice.dto.NotificationCommentResponseDTO;
import com.trackit.socialservice.dto.NotificationResponseDTO;
import com.trackit.socialservice.dto.NotificationType;
import com.trackit.socialservice.dto.NotificationsResponseDTO;
import com.trackit.socialservice.dto.PersonResponseDTO;
import com.trackit.socialservice.model.Comment;
import com.trackit.socialservice.model.Follow;
import com.trackit.socialservice.model.Post;
import com.trackit.socialservice.model.Profile;
import com.trackit.socialservice.repository.CommentRepository;
import com.trackit.socialservice.repository.FollowRepository;
import com.trackit.socialservice.repository.PartnershipRepository;
import com.trackit.socialservice.repository.PostRepository;
import com.trackit.socialservice.repository.ProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What others did that the user should know about: asked to follow them or to share a household, accepted either, or
 * commented where they'd want to read it. Nothing is stored apart from the newest one seen. The rest is read from
 * follows, partnerships and comments each time, so a withdrawn request, a deleted comment or someone blocked
 * disappears from here by itself.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class NotificationService {

    static final int PAGE = 20;
    static final int MOST_COUNTED = 100;
    //Before anything was written, for someone who never looked
    private static final LocalDateTime START = LocalDateTime.of(1970, 1, 1, 0, 0);

    private final ProfileRepository profileRepository;
    private final FollowRepository followRepository;
    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final PartnershipRepository partnershipRepository;
    private final PeopleService peopleService;
    private final Clock clock;

    private record Event(String id, NotificationType type, LocalDateTime at, UUID personId, Comment comment) {}

    @Transactional(readOnly = true)
    public NotificationsResponseDTO notifications(UUID userId, String before) {
        List<Event> events = Stream.of(requests(userId, START, before(before), PAGE + 1),
                        others(userId, START, before(before), PAGE + 1))
                .flatMap(List::stream).sorted(Comparator.comparing(Event::at).reversed().thenComparing(Event::id))
                .toList();
        List<Event> shown = events.stream().limit(PAGE).toList();
        Map<UUID, PersonResponseDTO> people = peopleService.seenBy(userId,
                shown.stream().map(Event::personId).collect(Collectors.toSet()));
        Map<UUID, Post> posts = postRepository.findAllById(shown.stream().map(Event::comment).filter(Objects::nonNull)
                .map(Comment::getPostId).collect(Collectors.toSet())).stream()
                .collect(Collectors.toMap(Post::getId, Function.identity()));
        LocalDateTime seen = lastSeen(userId);
        return new NotificationsResponseDTO(
                shown.stream().map(event -> new NotificationResponseDTO(event.id(), event.type().name(),
                        Instants.of(event.at(), clock), people.get(event.personId()),
                        commentOf(event.comment(), posts, userId))).toList(),
                seen == null ? null : Instants.of(seen, clock),
                events.size() > PAGE ? Instants.of(shown.getLast().at(), clock) : null);
    }

    //Later than the newest one seen. A request or invitation already answered, on Social for example, isn't news anymore.
    @Transactional(readOnly = true)
    public int countNew(UUID userId) {
        LocalDateTime seen = Objects.requireNonNullElse(lastSeen(userId), START);
        LocalDateTime end = before(null);
        long waiting = followRepository.requestsTo(userId, seen, end, Limit.of(MOST_COUNTED)).stream()
                .filter(request -> !request.isAccepted()).count()
                + partnershipRepository.invitationsTo(userId, seen, end, Limit.of(MOST_COUNTED)).stream()
                .filter(invitation -> !invitation.isAccepted()).count();
        return (int) Math.min(MOST_COUNTED, waiting + others(userId, seen, end, MOST_COUNTED).size());
    }

    //Never later than now, or what comes next would count as seen
    public void markSeen(UUID userId, String until) {
        LocalDateTime time = Instants.parse(until, clock);
        LocalDateTime now = LocalDateTime.now(clock);
        profileRepository.markSeen(userId, time.isAfter(now) ? now : time);
    }

    //What waits for the user's answer, or did: requests to follow them and invitations to share a household
    private List<Event> requests(UUID userId, LocalDateTime after, LocalDateTime before, int most) {
        Limit limit = Limit.of(most);
        return Stream.concat(
                followRepository.requestsTo(userId, after, before, limit).stream().map(follow ->
                        ofPerson(NotificationType.FOLLOW_REQUEST, follow.getRequestedAt(), follow.getFollowerId())),
                partnershipRepository.invitationsTo(userId, after, before, limit).stream().map(invitation ->
                        ofPerson(NotificationType.PARTNER_INVITATION, invitation.getInvitedAt(),
                                invitation.getInviterId()))).toList();
    }

    //Acceptances and comments
    private List<Event> others(UUID userId, LocalDateTime after, LocalDateTime before, int most) {
        Limit limit = Limit.of(most);
        return Stream.of(
                followRepository.acceptancesOf(userId, after, before, limit).stream().map(follow ->
                        ofPerson(NotificationType.REQUEST_ACCEPTED, follow.getAcceptedAt(), follow.getFolloweeId())),
                partnershipRepository.acceptancesOf(userId, after, before, limit).stream().map(accepted ->
                        ofPerson(NotificationType.PARTNER_ACCEPTED, accepted.getAcceptedAt(), accepted.getInviteeId())),
                commentRepository.toldTo(userId, after, before, limit).stream().map(comment ->
                        new Event(comment.getId().toString(), NotificationType.COMMENT, comment.getWrittenAt(),
                                comment.getAuthorId(), comment)))
                .flatMap(Function.identity()).toList();
    }

    private static Event ofPerson(NotificationType type, LocalDateTime at, UUID personId) {
        return new Event(type + ":" + personId, type, at, personId, null);
    }

    private static NotificationCommentResponseDTO commentOf(Comment comment, Map<UUID, Post> posts, UUID userId) {
        if (comment == null) return null;
        Post post = posts.get(comment.getPostId());
        return new NotificationCommentResponseDTO(comment.getId().toString(), comment.getBody(),
                post.getId().toString(), post.getInstrumentName(), post.getAuthorId().equals(userId));
    }

    private LocalDateTime before(String instant) {
        return Instants.before(instant, clock);
    }

    private LocalDateTime lastSeen(UUID userId) {
        return profileRepository.findById(userId).map(Profile::getNotificationsSeenAt).orElse(null);
    }
}
