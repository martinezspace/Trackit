package com.trackit.socialservice.service;

import com.trackit.socialservice.client.OwnerDataClient;
import com.trackit.socialservice.config.ClockConfig;
import com.trackit.socialservice.dto.CommentResponseDTO;
import com.trackit.socialservice.dto.client.AccountDTO;
import com.trackit.socialservice.dto.client.TradeDTO;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.model.Profile;
import com.trackit.socialservice.model.SharedAccount;
import com.trackit.socialservice.model.Sharing;
import com.trackit.socialservice.repository.ProfileRepository;
import com.trackit.socialservice.repository.SharedAccountRepository;
import com.trackit.socialservice.repository.SharingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

//Against the real database, because who sees which comments depends on the queries
@DataJpaTest
@Import({CommentService.class, PostService.class, FollowService.class, AccountSharing.class, Audience.class,
        ClockConfig.class})
class CommentServiceTest {

    @Autowired private CommentService comments;
    @Autowired private PostService posts;
    @Autowired private FollowService follows;
    @Autowired private ProfileRepository profiles;
    @Autowired private SharingRepository sharings;
    @Autowired private SharedAccountRepository sharedAccounts;
    @MockitoBean private OwnerDataClient owners;

    private UUID ola;
    private UUID adam;
    private UUID kasia;
    private UUID post;

    @BeforeEach
    void setUp() {
        ola = profile("ola");
        adam = profile("adam");
        kasia = profile("kasia");
        UUID account = UUID.randomUUID();
        sharedAccounts.save(new SharedAccount(ola, account));
        when(owners.accounts(ola)).thenReturn(List.of(new AccountDTO(account, "IKE", "XTB", true, "My XTB")));
        TradeDTO trade = new TradeDTO(UUID.randomUUID(), LocalDate.of(2026, 12, 18), "BUY", account, UUID.randomUUID(), "ASML",
                "ASML", BigDecimal.ONE, new BigDecimal("7.5"), new BigDecimal("10.0"), List.of(), List.of(), null, null);
        when(owners.trades(eq(ola), any())).thenReturn(List.of(trade));
        post = UUID.fromString(posts.publish(ola, trade.id().toString(), "Added a little.").id());
        for (UUID follower : List.of(adam, kasia)) {
            follows.follow(follower, ola);
            follows.accept(ola, follower);
        }
    }

    @Test
    void write_isSeenByWhoeverSeesThePost_oldestFirst_andCountsOnIt() {
        comments.write(adam, post, "  Good call.  ");
        comments.write(ola, post, "Thanks!");

        assertThat(comments.commentsOn(kasia, post))
                .extracting(comment -> comment.author().handle(), CommentResponseDTO::body, CommentResponseDTO::mine,
                        CommentResponseDTO::canDelete)
                .containsExactly(tuple("adam", "Good call.", false, false), tuple("ola", "Thanks!", false, false));
        assertThat(comments.commentsOn(ola, post)).extracting(CommentResponseDTO::canDelete).containsExactly(true, true);
        assertThat(posts.post(kasia, post).comments()).isEqualTo(2);
        assertThat(posts.feed(kasia, null).posts().getFirst().comments()).isEqualTo(2);
    }

    @Test
    void write_isRefused_forSomeoneWhoDoesntSeeThePost_orWithoutWords() {
        UUID stranger = profile("ewa");

        assertThatThrownBy(() -> comments.write(stranger, post, "Hi")).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> comments.commentsOn(stranger, post)).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> comments.write(adam, post, " ")).hasMessage("A comment needs a few words");
        assertThatThrownBy(() -> comments.write(adam, post, "x".repeat(2001)))
                .hasMessage("A comment can be at most 2,000 characters");
    }

    @Test
    void edit_isOnlyForItsAuthor_andMarksItEdited() {
        UUID id = UUID.fromString(comments.write(adam, post, "Good call.").id());

        assertThat(comments.edit(adam, id, "Great call.").editedAt()).isNotNull();
        assertThatThrownBy(() -> comments.edit(ola, id, "Changed")).isInstanceOf(ResourceNotFoundException.class);
        assertThat(comments.commentsOn(kasia, post)).extracting(CommentResponseDTO::body).containsExactly("Great call.");
    }

    @Test
    void delete_isForItsAuthorAndThePostsAuthor_only() {
        UUID first = UUID.fromString(comments.write(adam, post, "One").id());
        UUID second = UUID.fromString(comments.write(adam, post, "Two").id());

        assertThatThrownBy(() -> comments.delete(kasia, first)).isInstanceOf(ResourceNotFoundException.class);
        comments.delete(adam, first);
        comments.delete(ola, second);
        comments.delete(ola, second);

        assertThat(comments.commentsOn(ola, post)).isEmpty();
    }

    @Test
    void commentsOn_leaveOutPeopleBlockedEitherWay() {
        comments.write(adam, post, "Good call.");
        comments.write(kasia, post, "Agreed.");
        follows.block(kasia, adam);

        assertThat(comments.commentsOn(kasia, post)).extracting(CommentResponseDTO::body).containsExactly("Agreed.");
        assertThat(posts.post(kasia, post).comments()).isEqualTo(1);
        assertThat(comments.commentsOn(ola, post)).hasSize(2);
    }

    private UUID profile(String handle) {
        Profile profile = new Profile();
        profile.setUserId(UUID.randomUUID());
        profile.setHandle(handle);
        profile.setDisplayName(handle);
        UUID id = profiles.saveAndFlush(profile).getUserId();
        sharings.save(new Sharing(id));
        return id;
    }
}
