package com.trackit.socialservice.service;

import com.trackit.socialservice.client.OwnerDataClient;
import com.trackit.socialservice.dto.HouseholdSharingDTO;
import com.trackit.socialservice.dto.NotificationResponseDTO;
import com.trackit.socialservice.dto.NotificationsResponseDTO;
import com.trackit.socialservice.model.Post;
import com.trackit.socialservice.model.Profile;
import com.trackit.socialservice.repository.PostRepository;
import com.trackit.socialservice.repository.ProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.when;

//Against the real database, because who is told what depends on the queries. Every action happens a minute later.
@DataJpaTest
@Import({NotificationService.class, PeopleService.class, FollowService.class, CommentService.class, PostService.class,
        AccountSharing.class, Audience.class, PartnerService.class, HouseholdChoices.class})
class NotificationServiceTest {

    @Autowired private NotificationService notifications;
    @Autowired private FollowService follows;
    @Autowired private PartnerService partners;
    @Autowired private CommentService comments;
    @Autowired private ProfileRepository profiles;
    @Autowired private PostRepository posts;
    @MockitoBean private OwnerDataClient owners;
    @MockitoBean private Clock clock;

    private Instant now = Instant.parse("2026-12-21T10:00:00Z");
    private UUID me;
    private UUID ola;
    private UUID adam;

    @BeforeEach
    void setUp() {
        when(clock.getZone()).thenReturn(ZoneOffset.UTC);
        when(clock.instant()).thenAnswer(call -> now = now.plusSeconds(60));
        me = profile("marcin");
        ola = profile("ola");
        adam = profile("adam");
    }

    @Test
    void notifications_tellAboutRequestsAcceptancesAndComments_newestFirst() {
        follows.follow(ola, me);
        follows.follow(me, adam);
        follows.accept(adam, me);
        follows.accept(me, ola);
        UUID post = post(me, "ASML");
        comments.write(ola, post, "Good call.");

        NotificationsResponseDTO answer = notifications.notifications(me, null);

        assertThat(answer.notifications())
                .extracting(NotificationResponseDTO::type, each -> each.person().handle(), NotificationResponseDTO::at)
                .containsExactly(tuple("COMMENT", "ola", "2026-12-21T10:05:00Z"),
                        tuple("REQUEST_ACCEPTED", "adam", "2026-12-21T10:03:00Z"),
                        tuple("FOLLOW_REQUEST", "ola", "2026-12-21T10:01:00Z"));
        assertThat(answer.notifications().getFirst().comment())
                .extracting("body", "postId", "instrumentName", "onOwnPost")
                .containsExactly("Good call.", post.toString(), "ASML", true);
        //Answered already, so she follows and nothing waits
        assertThat(answer.notifications().getLast().person().followsYou()).isTrue();
        assertThat(answer.seenUntil()).isNull();
        assertThat(answer.older()).isNull();
    }

    @Test
    void notifications_leaveOutWhatTheUserDid() {
        follows.follow(me, ola);
        comments.write(me, post(me, "ASML"), "A thought.");

        assertThat(notifications.notifications(me, null).notifications()).isEmpty();
        assertThat(notifications.countNew(me)).isZero();
    }

    @Test
    void notifications_tellAboutCommentsWrittenAfterTheUsers_onSomeoneElsesPost() {
        befriend(me, ola);
        befriend(adam, ola);
        seeEverything();
        UUID post = post(ola, "Novo Nordisk");
        comments.write(adam, post, "Before mine");
        comments.write(me, post, "Mine");
        comments.write(ola, post, "The author's answer");

        assertThat(notifications.countNew(me)).isEqualTo(1);
        assertThat(notifications.notifications(me, null).notifications().getFirst().comment())
                .extracting("body", "onOwnPost").containsExactly("The author's answer", false);
    }

    @Test
    void notifications_stopTellingAboutAPost_theUserDoesntSeeAnymore() {
        befriend(me, ola);
        UUID post = post(ola, "Novo Nordisk");
        comments.write(me, post, "Mine");
        comments.write(ola, post, "Hers");
        follows.unfollow(me, ola);

        assertThat(notifications.notifications(me, null).notifications()).isEmpty();
    }

    @Test
    void notifications_tellBothSidesAboutAPartnerInvitation_untilItIsWithdrawn() {
        partners.invite(ola, me, new HouseholdSharingDTO(true, List.of()));
        partners.invite(adam, me, new HouseholdSharingDTO(true, List.of()));

        assertThat(notifications.countNew(me)).isEqualTo(2);
        assertThat(notifications.notifications(me, null).notifications())
                .extracting(NotificationResponseDTO::type, each -> each.person().handle(),
                        each -> each.person().partner())
                .containsExactly(tuple("PARTNER_INVITATION", "adam", "INVITED_YOU"),
                        tuple("PARTNER_INVITATION", "ola", "INVITED_YOU"));

        partners.removeInvitation(adam, me);
        partners.accept(me, ola, new HouseholdSharingDTO(true, List.of()));

        assertThat(notifications.countNew(me)).isZero();
        assertThat(notifications.countNew(ola)).isEqualTo(1);
        assertThat(notifications.notifications(ola, null).notifications())
                .extracting(NotificationResponseDTO::type, each -> each.person().handle())
                .containsExactly(tuple("PARTNER_ACCEPTED", "marcin"));

        partners.end(me);
        assertThat(notifications.notifications(me, null).notifications()).isEmpty();
        assertThat(notifications.notifications(ola, null).notifications()).isEmpty();
    }

    @Test
    void notifications_tellAPartnerAboutCommentsAfterTheirs_untilItEnds() {
        partners.invite(me, ola, new HouseholdSharingDTO(true, List.of()));
        partners.accept(ola, me, new HouseholdSharingDTO(true, List.of()));
        seeEverything();
        UUID post = post(ola, "Novo Nordisk");
        comments.write(me, post, "Mine");
        comments.write(ola, post, "Hers");
        assertThat(notifications.countNew(me)).isEqualTo(1);

        partners.end(ola);

        assertThat(notifications.notifications(me, null).notifications()).isEmpty();
    }

    @Test
    void notifications_forgetWithdrawnRequests_deletedComments_andPeopleBlockedEitherWay() {
        befriend(ola, me);
        befriend(adam, me);
        seeEverything();
        UUID ewa = profile("ewa");
        follows.follow(ewa, me);
        UUID post = post(me, "ASML");
        UUID deleted = UUID.fromString(comments.write(ola, post, "Oops").id());
        comments.write(adam, post, "Rude");
        assertThat(notifications.countNew(me)).isEqualTo(3);

        follows.unfollow(ewa, me);
        comments.delete(ola, deleted);
        assertThat(notifications.countNew(me)).isEqualTo(1);
        follows.block(adam, me);

        assertThat(notifications.countNew(me)).isZero();
        assertThat(notifications.notifications(me, null).notifications())
                .extracting(each -> each.person().handle()).containsExactly("ola");
    }

    @Test
    void countNew_leavesOutRequestsAlreadyAnswered() {
        follows.follow(ola, me);
        follows.follow(adam, me);
        assertThat(notifications.countNew(me)).isEqualTo(2);

        follows.accept(me, ola);

        assertThat(notifications.countNew(me)).isEqualTo(1);
    }

    @Test
    void markSeen_leavesOnlyWhatComesLater_andNeverGoesBack() {
        follows.follow(ola, me);
        follows.follow(adam, me);
        List<NotificationResponseDTO> both = notifications.notifications(me, null).notifications();

        notifications.markSeen(me, both.getFirst().at());
        notifications.markSeen(me, both.getLast().at());

        assertThat(notifications.countNew(me)).isZero();
        assertThat(notifications.notifications(me, null).seenUntil()).isEqualTo(both.getFirst().at());
        assertThat(notifications.countNew(ola)).isZero();
        comments.write(me, post(ola, me), "Hi");
        assertThat(notifications.countNew(ola)).isEqualTo(1);
    }

    @Test
    void markSeen_neverReachesIntoTheFuture_andRefusesWhatIsntATime() {
        notifications.markSeen(me, "2030-01-01T00:00:00Z");
        follows.follow(ola, me);

        assertThat(notifications.countNew(me)).isEqualTo(1);
        assertThatThrownBy(() -> notifications.markSeen(me, null)).hasMessage("The request can't be read");
    }

    @Test
    void notifications_comeInPages() {
        befriend(ola, me);
        UUID post = post(me, "ASML");
        for (int i = 1; i <= 25; i++) comments.write(ola, post, "Comment " + i);

        NotificationsResponseDTO first = notifications.notifications(me, null);
        NotificationsResponseDTO second = notifications.notifications(me, first.older());

        assertThat(first.notifications()).hasSize(20);
        assertThat(first.notifications().getLast().comment().body()).isEqualTo("Comment 6");
        assertThat(second.notifications()).hasSize(6);
        assertThat(second.notifications().getFirst().comment().body()).isEqualTo("Comment 5");
        assertThat(second.older()).isNull();
    }

    @Test
    void notifications_areEmpty_withoutAProfile() {
        UUID nobody = UUID.randomUUID();

        assertThat(notifications.notifications(nobody, null).notifications()).isEmpty();
        assertThat(notifications.countNew(nobody)).isZero();
        notifications.markSeen(nobody, "2026-12-21T10:00:00Z");
    }

    private void befriend(UUID follower, UUID followee) {
        follows.follow(follower, followee);
        follows.accept(followee, follower);
    }

    private void seeEverything() {
        notifications.markSeen(me, "2030-01-01T00:00:00Z");
    }

    //The author's follower can comment on it
    private UUID post(UUID author, UUID follower) {
        befriend(follower, author);
        return post(author, "ASML");
    }

    private UUID post(UUID author, String instrument) {
        Post post = new Post();
        post.setId(UUID.randomUUID());
        post.setAuthorId(author);
        post.setTradeId(UUID.randomUUID());
        post.setSide("BUY");
        post.setTradedOn(LocalDate.of(2026, 12, 18));
        post.setInstrumentId(UUID.randomUUID());
        post.setInstrumentName(instrument);
        post.setBody("Added a little.");
        post.setPublishedAt(LocalDateTime.of(2026, 12, 18, 19, 30));
        return posts.saveAndFlush(post).getId();
    }

    private UUID profile(String handle) {
        Profile profile = new Profile();
        profile.setUserId(UUID.randomUUID());
        profile.setHandle(handle);
        profile.setDisplayName(handle);
        return profiles.saveAndFlush(profile).getUserId();
    }
}
