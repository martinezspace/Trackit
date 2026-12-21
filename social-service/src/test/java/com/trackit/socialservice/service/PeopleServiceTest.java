package com.trackit.socialservice.service;

import com.trackit.socialservice.config.ClockConfig;
import com.trackit.socialservice.dto.PersonPageResponseDTO;
import com.trackit.socialservice.dto.PersonResponseDTO;
import com.trackit.socialservice.dto.SuggestionResponseDTO;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.model.Profile;
import com.trackit.socialservice.repository.ProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

//Against the real database, because who can be seen depends on the queries
@DataJpaTest
@Import({PeopleService.class, Audience.class, FollowService.class, ClockConfig.class})
class PeopleServiceTest {

    @Autowired private PeopleService people;
    @Autowired private FollowService follows;
    @Autowired private ProfileRepository profiles;

    private UUID me;
    private UUID ola;
    private UUID adam;

    @BeforeEach
    void setUp() {
        me = profile("marcin", "Marcin");
        ola = profile("ola_k", "Ola Kowalska");
        adam = profile("adam", "Adam");
    }

    @Test
    void search_findsHandlesFromTheStartAndNamesAnywhere_butNotTheUser() {
        assertThat(people.search(me, "@OLA")).extracting(PersonResponseDTO::handle).containsExactly("ola_k");
        assertThat(people.search(me, "kowal")).extracting(PersonResponseDTO::handle).containsExactly("ola_k");
        assertThat(people.search(me, "dam")).extracting(PersonResponseDTO::handle).containsExactly("adam");
        assertThat(people.search(me, "marcin")).isEmpty();
    }

    @Test
    void search_treatsWildcardsAsLetters() {
        assertThat(people.search(me, "a_")).isEmpty();
        assertThat(people.search(me, "%a")).isEmpty();
        assertThat(people.search(me, "ola_")).extracting(PersonResponseDTO::handle).containsExactly("ola_k");
    }

    @Test
    void search_findsNobody_forOneLetter() {
        assertThat(people.search(me, "a")).isEmpty();
    }

    @Test
    void followingTakesApproval_andTwoWhoFollowEachOtherAreFriends() {
        follows.follow(me, ola);
        assertThat(people.page(me, "ola_k").person().following()).isEqualTo("REQUESTED");
        assertThat(people.requests(ola)).extracting(PersonResponseDTO::handle).containsExactly("marcin");
        assertThat(people.requests(ola).getFirst().requestedYou()).isTrue();

        follows.accept(ola, me);
        follows.follow(ola, me);
        follows.accept(me, ola);

        PersonPageResponseDTO page = people.page(me, "ola_k");
        assertThat(page.person().following()).isEqualTo("FOLLOWING");
        assertThat(page.person().followsYou()).isTrue();
        assertThat(page.followers()).isEqualTo(1);
        assertThat(page.following()).isEqualTo(1);
        assertThat(people.followers(me)).extracting(PersonResponseDTO::handle).containsExactly("ola_k");
        assertThat(people.requests(ola)).isEmpty();
    }

    @Test
    void followingListsRequestsToo_butFollowersOnlyThoseAccepted() {
        follows.follow(me, ola);
        follows.follow(me, adam);
        follows.accept(adam, me);

        assertThat(people.following(me)).extracting(PersonResponseDTO::handle, PersonResponseDTO::following)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("adam", "FOLLOWING"),
                        org.assertj.core.groups.Tuple.tuple("ola_k", "REQUESTED"));
        assertThat(people.followers(ola)).isEmpty();
    }

    @Test
    void blockingEndsFollowsAndHidesEachFromTheOther_untilUnblocked() {
        follows.follow(me, ola);
        follows.accept(ola, me);
        follows.follow(ola, me);

        follows.block(ola, me);

        assertThat(people.following(me)).isEmpty();
        assertThat(people.requests(me)).isEmpty();
        assertThat(people.search(me, "ola")).isEmpty();
        assertThat(people.search(ola, "marcin")).isEmpty();
        assertThatThrownBy(() -> people.page(me, "ola_k")).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> follows.follow(me, ola)).isInstanceOf(ResourceNotFoundException.class);
        assertThat(people.blocked(ola)).extracting(PersonResponseDTO::handle).containsExactly("marcin");

        follows.unblock(ola, me);

        assertThat(people.page(me, "ola_k").person().following()).isEqualTo("NONE");
    }

    @Test
    void suggestions_arePeopleFollowedByThoseTheUserFollows_notYetFollowedOrBlocked() {
        UUID kasia = profile("kasia", "Kasia");
        UUID ewa = profile("ewa", "Ewa");
        follows.follow(me, ola);
        follows.accept(ola, me);
        follows.follow(me, adam);
        follows.accept(adam, me);
        for (UUID by : List.of(ola, adam)) {
            follows.follow(by, kasia);
            follows.accept(kasia, by);
        }
        follows.follow(ola, ewa);
        follows.accept(ewa, ola);
        follows.follow(adam, me);
        follows.accept(me, adam);

        assertThat(people.suggestions(me)).extracting(each -> each.person().handle(), SuggestionResponseDTO::followedBy,
                        SuggestionResponseDTO::followedByCount)
                .containsExactly(tuple("kasia", List.of("Adam", "Ola Kowalska"), 2L), tuple("ewa", List.of("Ola Kowalska"), 1L));

        follows.follow(me, kasia);
        follows.block(me, ewa);
        assertThat(people.suggestions(me)).isEmpty();
    }

    @Test
    void page_isNotFound_forAHandleNobodyHas() {
        assertThatThrownBy(() -> people.page(me, "nobody")).hasMessage("That person can't be found");
    }

    private UUID profile(String handle, String name) {
        Profile profile = new Profile();
        profile.setUserId(UUID.randomUUID());
        profile.setHandle(handle);
        profile.setDisplayName(name);
        return profiles.saveAndFlush(profile).getUserId();
    }
}
