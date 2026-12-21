package com.trackit.socialservice.service;

import com.trackit.socialservice.client.OwnerDataClient;
import com.trackit.socialservice.config.ClockConfig;
import com.trackit.socialservice.dto.HouseholdSharingDTO;
import com.trackit.socialservice.dto.FeedResponseDTO;
import com.trackit.socialservice.dto.OfferedTradeResponseDTO;
import com.trackit.socialservice.dto.PostLabel;
import com.trackit.socialservice.dto.PostResponseDTO;
import com.trackit.socialservice.dto.PostShareResponseDTO;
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
import org.springframework.web.client.ResourceAccessException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

//Against the real database, because who sees which posts depends on the queries
@DataJpaTest
@Import({PostService.class, FollowService.class, AccountSharing.class, Audience.class,
        PartnerService.class, HouseholdChoices.class, PeopleService.class, ClockConfig.class})
class PostServiceTest {

    @Autowired private PostService posts;
    @Autowired private FollowService follows;
    @Autowired private PartnerService partners;
    @Autowired private ProfileRepository profiles;
    @Autowired private SharingRepository sharings;
    @Autowired private SharedAccountRepository sharedAccounts;
    @MockitoBean private OwnerDataClient owners;

    //Everyone's shared account in these tests, and one nobody shares
    private static final UUID IKE = UUID.randomUUID();
    private static final UUID HIDDEN = UUID.randomUUID();

    private UUID me;
    private UUID ola;
    private UUID adam;
    private final TradeDTO bought = trade("BUY", "0.0", "3.0");
    private final TradeDTO sold = trade("SELL", "5.1", "0.0");

    @BeforeEach
    void setUp() {
        me = profile("marcin");
        ola = profile("ola");
        adam = profile("adam");
        when(owners.trades(eq(me), any())).thenReturn(List.of(bought, sold));
        when(owners.trades(eq(ola), any())).thenReturn(List.of(bought));
        when(owners.accounts(any())).thenReturn(List.of(new AccountDTO(IKE, "IKE", "XTB", true, "My XTB"),
                new AccountDTO(HIDDEN, "BROKERAGE", "XTB", true, "My XTB")));
    }

    @Test
    void offered_andPublish_areOnlyForTradesInSharedAccounts_whichThePostNames() {
        TradeDTO hidden = trade("BUY", "0.0", "1.0", HIDDEN);
        when(owners.trades(eq(me), any())).thenReturn(List.of(bought, hidden));
        SharedAccount ike = sharedAccounts.findById(new SharedAccount.Key(me, IKE)).orElseThrow();
        ike.setPublicName("Long term");

        assertThat(posts.offered(me)).extracting(OfferedTradeResponseDTO::tradeId, OfferedTradeResponseDTO::accountType,
                        OfferedTradeResponseDTO::accountName)
                .containsExactly(tuple(bought.id().toString(), "IKE", "Long term"));
        assertThatThrownBy(() -> posts.publish(me, hidden.id().toString(), "Hi"))
                .hasMessage("Only trades in accounts you share can be posted about");
        assertThat(posts.publish(me, bought.id().toString(), "Hi")).extracting(PostResponseDTO::accountType,
                PostResponseDTO::broker, PostResponseDTO::accountName).containsExactly("IKE", "XTB", "Long term");
    }

    @Test
    void offered_isNothing_onceTheAccountIsClosed() {
        when(owners.accounts(any())).thenReturn(List.of(new AccountDTO(IKE, "IKE", "XTB", false, "My XTB")));

        assertThat(posts.offered(me)).isEmpty();
    }

    @Test
    void offered_leavesOutTradesWithAPostOrDismissed() {
        posts.publish(me, bought.id().toString(), "Small on purpose.");
        assertThat(posts.offered(me)).extracting(OfferedTradeResponseDTO::side).containsExactly("SELL");

        when(owners.trades(eq(me), any())).thenReturn(List.of(bought, sold, trade("BUY", "1.0", "2.0")));
        posts.dismiss(me, List.of(sold.id().toString()));

        assertThat(posts.offered(me)).extracting(OfferedTradeResponseDTO::percentAfter).containsExactly("2.0");
    }

    @Test
    void offered_isNothing_withoutAProfileOrWhenInvestmentsCantBeReached() {
        assertThat(posts.offered(UUID.randomUUID())).isEmpty();

        when(owners.trades(eq(me), any())).thenThrow(new ResourceAccessException("down"));
        assertThat(posts.offered(me)).isEmpty();
    }

    @Test
    void publish_keepsWhatTheTradeDid_andTheSplitOnlyWhenItIsShared() {
        PostResponseDTO post = posts.publish(me, bought.id().toString(), "  My first single company.  ");

        assertThat(post.body()).isEqualTo("My first single company.");
        assertThat(post.label()).isEqualTo("NEW");
        assertThat(post.percentAfter()).isEqualTo("3.0");
        assertThat(post.mine()).isTrue();
        assertThat(post.split()).isEmpty();

        Sharing sharing = sharings.findById(me).orElseThrow();
        sharing.setPortfolioInPosts(true);
        PostResponseDTO withSplit = posts.publish(me, sold.id().toString(), "Sold everything.");

        assertThat(withSplit.label()).isEqualTo("SOLD");
        assertThat(withSplit.split()).extracting(PostShareResponseDTO::name, PostShareResponseDTO::percentBefore,
                        PostShareResponseDTO::percentAfter)
                .containsExactly(tuple("Vanguard", "90.0", "95.0"), tuple("Novo Nordisk", "5.1", null),
                        tuple("", "4.9", "5.0"));
    }

    @Test
    void publish_refusesATradeNotOffered_aSecondPost_andAnEmptyOne() {
        assertThatThrownBy(() -> posts.publish(me, UUID.randomUUID().toString(), "Hi"))
                .hasMessage("That trade can't be posted about anymore");
        assertThatThrownBy(() -> posts.publish(me, bought.id().toString(), "   "))
                .hasMessage("A post needs a few words");
        assertThatThrownBy(() -> posts.publish(me, bought.id().toString(), "x".repeat(5001)))
                .hasMessage("A post can be at most 5,000 characters");
        posts.publish(me, bought.id().toString(), "Once");
        assertThatThrownBy(() -> posts.publish(me, bought.id().toString(), "Twice"))
                .hasMessage("That trade already has a post");
        assertThatThrownBy(() -> posts.publish(UUID.randomUUID(), bought.id().toString(), "Hi"))
                .hasMessage("Make your profile first");
    }

    @Test
    void feed_hasTheUsersOwnPostsAndThoseOfPeopleTheyFollow_onlyOnceAccepted() {
        posts.publish(ola, bought.id().toString(), "Ola's");
        follows.follow(me, ola);
        assertThat(posts.feed(me, null).posts()).isEmpty();
        assertThatThrownBy(() -> posts.postsOf(me, "ola", null)).isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Only their followers see their posts");

        follows.accept(ola, me);
        posts.publish(me, sold.id().toString(), "Mine");

        assertThat(posts.feed(me, null).posts()).extracting(post -> post.author().handle(), PostResponseDTO::mine)
                .containsExactlyInAnyOrder(tuple("ola", false), tuple("marcin", true));
        assertThat(posts.postsOf(me, "ola", null).posts()).hasSize(1);
        assertThat(posts.feed(adam, null).posts()).isEmpty();
    }

    @Test
    void feed_hasThePartnersPosts_untilItEnds() {
        posts.publish(ola, bought.id().toString(), "Ola's");
        partners.invite(ola, me, new HouseholdSharingDTO(true, List.of()));
        assertThat(posts.feed(me, null).posts()).isEmpty();

        partners.accept(me, ola, new HouseholdSharingDTO(true, List.of()));
        assertThat(posts.feed(me, null).posts()).hasSize(1);
        assertThat(posts.postsOf(me, "ola", null).posts()).hasSize(1);

        partners.end(ola);
        assertThat(posts.feed(me, null).posts()).isEmpty();
        assertThatThrownBy(() -> posts.postsOf(me, "ola", null)).hasMessage("Only their followers see their posts");
    }

    @Test
    void feed_comesInPages_newestFirst() {
        List<TradeDTO> many = new ArrayList<>();
        for (int i = 0; i < 25; i++) many.add(trade("BUY", "1.0", "2.0"));
        when(owners.trades(eq(me), any())).thenReturn(many);
        many.forEach(trade -> posts.publish(me, trade.id().toString(), "Post"));

        FeedResponseDTO first = posts.feed(me, null);
        FeedResponseDTO second = posts.feed(me, first.older());

        assertThat(first.posts()).hasSize(20);
        assertThat(second.posts()).hasSize(5);
        assertThat(second.older()).isNull();
        assertThat(second.posts()).extracting(PostResponseDTO::id).doesNotContainAnyElementsOf(
                first.posts().stream().map(PostResponseDTO::id).toList());
    }

    @Test
    void edit_marksThePostEdited_andOnlyTheAuthorCanChangeOrDeleteIt() {
        PostResponseDTO post = posts.publish(me, bought.id().toString(), "First");
        UUID id = UUID.fromString(post.id());
        follows.follow(ola, me);
        follows.accept(me, ola);

        assertThat(posts.edit(me, id, "Second").editedAt()).isNotNull();
        assertThatThrownBy(() -> posts.edit(ola, id, "Hacked")).isInstanceOf(ResourceNotFoundException.class);
        posts.delete(ola, id);
        assertThat(posts.post(ola, id).body()).isEqualTo("Second");

        posts.delete(me, id);
        assertThatThrownBy(() -> posts.post(me, id)).hasMessage("That post can't be found");
    }

    @Test
    void labelOf_saysWhatTheTradeDidToThePosition() {
        assertThat(PostService.labelOf("BUY", BigDecimal.ZERO, BigDecimal.ONE)).isEqualTo(PostLabel.NEW);
        assertThat(PostService.labelOf("BUY", BigDecimal.ONE, BigDecimal.TWO)).isEqualTo(PostLabel.INCREASED);
        assertThat(PostService.labelOf("SELL", BigDecimal.TWO, BigDecimal.ONE)).isEqualTo(PostLabel.REDUCED);
        assertThat(PostService.labelOf("SELL", BigDecimal.ONE, BigDecimal.ZERO)).isEqualTo(PostLabel.SOLD);
        assertThat(PostService.labelOf("BUY", null, null)).isEqualTo(PostLabel.INCREASED);
    }

    private static TradeDTO trade(String type, String before, String after) {
        return trade(type, before, after, IKE);
    }

    private static TradeDTO trade(String type, String before, String after, UUID account) {
        UUID novo = UUID.randomUUID();
        UUID vanguard = UUID.randomUUID();
        List<TradeDTO.Share> sharesBefore = new ArrayList<>(List.of(share(vanguard, "Vanguard", "90.0")));
        List<TradeDTO.Share> sharesAfter = new ArrayList<>(List.of(share(vanguard, "Vanguard", "95.0")));
        if (new BigDecimal(before).signum() > 0) sharesBefore.add(share(novo, "Novo Nordisk", before));
        if (new BigDecimal(after).signum() > 0) sharesAfter.add(share(novo, "Novo Nordisk", after));
        return new TradeDTO(UUID.randomUUID(), LocalDate.of(2026, 12, 19), type, account, novo, "Novo Nordisk", "NVO",
                BigDecimal.TEN, new BigDecimal(before), new BigDecimal(after), sharesBefore, sharesAfter,
                new BigDecimal("4.9"), new BigDecimal("5.0"));
    }

    private static TradeDTO.Share share(UUID id, String name, String percent) {
        return new TradeDTO.Share(id, name, null, new BigDecimal(percent));
    }

    private UUID profile(String handle) {
        Profile profile = new Profile();
        profile.setUserId(UUID.randomUUID());
        profile.setHandle(handle);
        profile.setDisplayName(handle);
        UUID id = profiles.saveAndFlush(profile).getUserId();
        sharings.save(new Sharing(id));
        sharedAccounts.save(new SharedAccount(id, IKE));
        return id;
    }
}
