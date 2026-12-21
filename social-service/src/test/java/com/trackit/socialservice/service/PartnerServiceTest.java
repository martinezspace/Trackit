package com.trackit.socialservice.service;

import com.trackit.socialservice.config.ClockConfig;
import com.trackit.socialservice.dto.HouseholdResponseDTO;
import com.trackit.socialservice.dto.PersonResponseDTO;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.model.Partnership;
import com.trackit.socialservice.model.Profile;
import com.trackit.socialservice.repository.PartnershipRepository;
import com.trackit.socialservice.repository.ProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

//Against the real database, which has the last word on one partner each
@DataJpaTest
@Import({PartnerService.class, PeopleService.class, FollowService.class, Audience.class, ClockConfig.class})
class PartnerServiceTest {

    @Autowired private PartnerService partners;
    @Autowired private PeopleService people;
    @Autowired private FollowService follows;
    @Autowired private Audience audience;
    @Autowired private ProfileRepository profiles;
    @Autowired private PartnershipRepository partnerships;

    private UUID me;
    private UUID ola;
    private UUID adam;

    @BeforeEach
    void setUp() {
        me = profile("marcin");
        ola = profile("ola");
        adam = profile("adam");
    }

    @Test
    void invite_connectsNobody_untilItIsAccepted() {
        partners.invite(me, ola);

        assertThat(audience.sees(me, ola)).isFalse();
        assertThat(audience.sees(ola, me)).isFalse();
        assertThat(partners.household(me).invited().handle()).isEqualTo("ola");
        assertThat(partners.household(me).partner()).isNull();
        assertThat(partners.household(ola).invitations()).extracting(PersonResponseDTO::handle)
                .containsExactly("marcin");
        assertThat(people.page(me, "ola").person().partner()).isEqualTo("INVITED");
        assertThat(people.page(ola, "marcin").person().partner()).isEqualTo("INVITED_YOU");
    }

    @Test
    void accept_makesThemPartners_whoSeeEachOtherWithoutFollowing() {
        household(me, ola);

        HouseholdResponseDTO mine = partners.household(me);
        assertThat(mine.partner().handle()).isEqualTo("ola");
        assertThat(mine.partner().partner()).isEqualTo("PARTNER");
        assertThat(mine.partner().following()).isEqualTo("NONE");
        assertThat(mine.since()).isEqualTo(LocalDate.now().toString());
        assertThat(mine.invited()).isNull();
        assertThat(partners.household(ola).partner().handle()).isEqualTo("marcin");
        assertThat(audience.sees(me, ola)).isTrue();
        assertThat(audience.sees(ola, me)).isTrue();
        assertThat(audience.seenBy(ola)).containsExactlyInAnyOrder(ola, me);
        assertThat(audience.sees(adam, me)).isFalse();
    }

    @Test
    void accept_isOnlyForTheOneInvited() {
        partners.invite(me, ola);

        assertThatThrownBy(() -> partners.accept(me, ola)).isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("That invitation is gone");
        assertThatThrownBy(() -> partners.accept(adam, me)).isInstanceOf(ResourceNotFoundException.class);
        assertThat(partners.household(me).partner()).isNull();
    }

    @Test
    void accept_isNotFound_onceWithdrawnOrDeclined() {
        partners.invite(ola, me);
        partners.removeInvitation(ola, me);
        assertThatThrownBy(() -> partners.accept(me, ola)).hasMessage("That invitation is gone");

        partners.invite(ola, me);
        partners.removeInvitation(me, ola);
        assertThatThrownBy(() -> partners.accept(me, ola)).hasMessage("That invitation is gone");
    }

    @Test
    void nobodyHasTwoPartners() {
        household(me, ola);

        assertThatThrownBy(() -> partners.invite(me, adam)).hasMessage("You already have a partner. End that first");
        partners.invite(adam, me);
        assertThatThrownBy(() -> partners.accept(me, adam)).hasMessage("You already have a partner. End that first");
        assertThat(partners.household(me).partner().handle()).isEqualTo("ola");
        assertThat(audience.sees(adam, me)).isFalse();
    }

    @Test
    void inviting_someoneWithAPartner_doesntSaySo() {
        household(me, ola);

        partners.invite(adam, ola);

        assertThat(partners.household(adam).invited().partner()).isEqualTo("INVITED");
        assertThat(people.page(adam, "ola").person().partner()).isEqualTo("INVITED");
    }

    @Test
    void accept_withdrawsTheUsersOwnInvitationToSomebodyElse() {
        partners.invite(me, adam);
        partners.invite(ola, me);

        partners.accept(me, ola);

        assertThat(partners.household(adam).invitations()).isEmpty();
        assertThatThrownBy(() -> partners.accept(adam, me)).hasMessage("That invitation is gone");
    }

    @Test
    void invite_isOneAtATime_andNotToSomeoneWhoInvitedTheUser() {
        partners.invite(me, ola);
        partners.invite(me, ola);
        assertThat(partners.household(ola).invitations()).hasSize(1);
        assertThatThrownBy(() -> partners.invite(me, adam)).hasMessage("Withdraw your other invitation first");
        assertThatThrownBy(() -> partners.invite(ola, me))
                .hasMessage("They already invited you. Answer their invitation");
    }

    @Test
    void invite_refusesYourself_someoneMissing_andAnybodyWithoutAProfile() {
        assertThatThrownBy(() -> partners.invite(me, me)).hasMessage("You can't invite yourself");
        assertThatThrownBy(() -> partners.invite(me, UUID.randomUUID())).isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("That person can't be found");
        assertThatThrownBy(() -> partners.invite(UUID.randomUUID(), me)).hasMessage("Make your profile first");
    }

    @Test
    void end_isForBothAtOnce_andKeepsFollows() {
        household(me, ola);
        follows.follow(me, ola);
        follows.accept(ola, me);

        partners.end(ola);

        assertThat(partners.household(me).partner()).isNull();
        assertThat(partners.household(ola).partner()).isNull();
        assertThat(audience.sees(ola, me)).isFalse();
        assertThat(audience.sees(me, ola)).isTrue();
        partners.end(ola);
        household(me, adam);
        assertThat(partners.household(me).partner().handle()).isEqualTo("adam");
    }

    @Test
    void removeInvitation_neverEndsAPartnership() {
        household(me, ola);

        partners.removeInvitation(me, ola);

        assertThat(partners.household(me).partner().handle()).isEqualTo("ola");
    }

    @Test
    void block_endsThePartnershipAndInvitations_andNoneCanBeSent() {
        household(me, ola);
        partners.invite(adam, me);

        follows.block(ola, me);
        follows.block(me, adam);

        assertThat(partners.household(me).partner()).isNull();
        assertThat(partners.household(me).invitations()).isEmpty();
        assertThat(audience.sees(ola, me)).isFalse();
        assertThatThrownBy(() -> partners.invite(me, ola)).hasMessage("That person can't be found");
        assertThatThrownBy(() -> partners.invite(adam, me)).hasMessage("That person can't be found");
    }

    @Test
    void theDatabase_refusesASecondPartner() {
        household(me, ola);
        Partnership second = Partnership.invitation(adam, me, LocalDateTime.now());
        second.accept(LocalDateTime.now());

        assertThatThrownBy(() -> partnerships.saveAndFlush(second)).isInstanceOf(DataIntegrityViolationException.class);
    }

    private void household(UUID inviter, UUID invitee) {
        partners.invite(inviter, invitee);
        partners.accept(invitee, inviter);
        partnerships.flush();
    }

    private UUID profile(String handle) {
        Profile profile = new Profile();
        profile.setUserId(UUID.randomUUID());
        profile.setHandle(handle);
        profile.setDisplayName(handle);
        return profiles.saveAndFlush(profile).getUserId();
    }
}
