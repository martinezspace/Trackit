package com.trackit.socialservice.service;

import com.trackit.socialservice.client.OwnerDataClient;
import com.trackit.socialservice.config.ClockConfig;
import com.trackit.socialservice.dto.HouseholdAccountDTO;
import com.trackit.socialservice.dto.HouseholdResponseDTO;
import com.trackit.socialservice.dto.HouseholdSharingDTO;
import com.trackit.socialservice.dto.PersonResponseDTO;
import com.trackit.socialservice.dto.client.AccountDTO;
import com.trackit.socialservice.dto.client.BankAccountDTO;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.model.HouseholdLevel;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.ResourceAccessException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

//Against the real database, which has the last word on one partner each
@DataJpaTest
@Import({PartnerService.class, HouseholdChoices.class, PeopleService.class, FollowService.class, Audience.class, ClockConfig.class})
class PartnerServiceTest {

    private static final UUID IKE = UUID.randomUUID();
    private static final UUID BANK = UUID.randomUUID();
    private static final UUID CLOSED = UUID.randomUUID();

    @Autowired private PartnerService partners;
    @MockitoBean private OwnerDataClient owners;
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
        partners.invite(me, ola, null);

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
    void accept_makesThemPartners_whoShareNothingUntilTheyChoose() {
        household(me, ola);

        HouseholdResponseDTO mine = partners.household(me);
        assertThat(mine.partner().handle()).isEqualTo("ola");
        assertThat(mine.partner().partner()).isEqualTo("PARTNER");
        assertThat(mine.partner().following()).isEqualTo("NONE");
        assertThat(mine.since()).isEqualTo(LocalDate.now().toString());
        assertThat(mine.invited()).isNull();
        assertThat(partners.household(ola).partner().handle()).isEqualTo("marcin");
        assertThat(mine.sharing()).isEqualTo(HouseholdSharingDTO.NOTHING);
        assertThat(audience.sees(me, ola)).isFalse();
        assertThat(audience.sees(ola, me)).isFalse();
        assertThat(audience.seenBy(ola)).containsExactly(ola);
    }

    @Test
    void theFollowerView_isSeenByThePartner_onlyWhenLetAndOnlyTheirWay() {
        partners.invite(me, ola, followerView());
        assertThat(audience.sees(ola, me)).isFalse();

        partners.accept(ola, me, null);

        assertThat(audience.sees(ola, me)).isTrue();
        assertThat(audience.seenBy(ola)).containsExactlyInAnyOrder(ola, me);
        assertThat(people.page(ola, "marcin").sharesWithYou()).isTrue();
        assertThat(audience.sees(me, ola)).isFalse();
        assertThat(audience.sees(adam, me)).isFalse();

        partners.share(me, ola, HouseholdSharingDTO.NOTHING);
        assertThat(audience.sees(ola, me)).isFalse();
        assertThat(people.page(ola, "marcin").sharesWithYou()).isFalse();
    }

    @Test
    void choices_areSavedWithTheInvitation_andToldOnlyToTheOneWhoMadeThem() {
        owns(me);
        HouseholdSharingDTO chosen = sharing(new HouseholdAccountDTO(BANK, HouseholdLevel.PAYMENTS),
                new HouseholdAccountDTO(IKE, HouseholdLevel.HOLDINGS));

        partners.invite(me, ola, chosen);

        assertThat(partners.household(me).sharing().accounts()).containsExactlyInAnyOrderElementsOf(chosen.accounts());
        assertThat(partners.household(ola).sharing()).isEqualTo(HouseholdSharingDTO.NOTHING);
        partners.accept(ola, me, null);
        assertThat(partners.household(me).sharing().accounts()).hasSize(2);
        assertThat(partners.household(ola).sharing()).isEqualTo(HouseholdSharingDTO.NOTHING);
    }

    @Test
    void choices_canOnlyBeOfOnesOwnOpenAccounts_ofTheRightKind() {
        owns(me);

        for (HouseholdAccountDTO wrong : List.of(
                new HouseholdAccountDTO(UUID.randomUUID(), HouseholdLevel.HOLDINGS),
                new HouseholdAccountDTO(UUID.randomUUID(), HouseholdLevel.PAYMENTS),
                new HouseholdAccountDTO(CLOSED, HouseholdLevel.BALANCE),
                new HouseholdAccountDTO(IKE, HouseholdLevel.PAYMENTS),
                new HouseholdAccountDTO(BANK, HouseholdLevel.HOLDINGS))) {
            assertThatThrownBy(() -> partners.invite(me, ola, sharing(wrong)))
                    .isInstanceOf(ResourceNotFoundException.class).hasMessage("That account can't be found");
        }
        assertThat(partners.household(me).invited()).isNull();
    }

    @Test
    void nothingIsShared_whenTheAccountsCantBeRead() {
        when(owners.bankAccounts(me)).thenThrow(new ResourceAccessException("down"));

        assertThatThrownBy(() -> partners.invite(me, ola,
                sharing(new HouseholdAccountDTO(BANK, HouseholdLevel.BALANCE))))
                .hasMessage("Your accounts can't be read right now. Try again in a moment.");
        assertThat(partners.household(me).invited()).isNull();
    }

    @Test
    void takingSomethingBack_worksEvenWhenTheAccountsCantBeRead() {
        owns(me);
        partners.invite(me, ola, sharing(new HouseholdAccountDTO(BANK, HouseholdLevel.PAYMENTS),
                new HouseholdAccountDTO(IKE, HouseholdLevel.HOLDINGS)));
        partners.accept(ola, me, null);
        when(owners.bankAccounts(me)).thenThrow(new ResourceAccessException("down"));
        when(owners.accounts(me)).thenThrow(new ResourceAccessException("down"));

        HouseholdSharingDTO less = sharing(new HouseholdAccountDTO(BANK, HouseholdLevel.BALANCE));
        partners.share(me, ola, less);
        partnerships.flush();

        assertThat(partners.household(me).sharing()).isEqualTo(less);
    }

    @Test
    void share_isForThePartnerOrSomeoneInvited_andNobodyElse() {
        partners.invite(me, ola, null);
        partners.share(me, ola, followerView());
        assertThat(partners.household(me).sharing().followerView()).isTrue();

        assertThatThrownBy(() -> partners.share(ola, me, followerView())).isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("You don't share a household");
        assertThatThrownBy(() -> partners.share(me, adam, followerView()))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void ending_takesEveryChoiceBack_alsoForALaterPartnershipOfTheSameTwo() {
        owns(me);
        partners.invite(me, ola, new HouseholdSharingDTO(true,
                List.of(new HouseholdAccountDTO(BANK, HouseholdLevel.PAYMENTS))));
        partners.accept(ola, me, null);
        partnerships.flush();

        partners.end(ola);
        household(me, ola);

        assertThat(partners.household(me).sharing()).isEqualTo(HouseholdSharingDTO.NOTHING);
        assertThat(audience.sees(ola, me)).isFalse();
    }

    @Test
    void accept_isOnlyForTheOneInvited() {
        partners.invite(me, ola, null);

        assertThatThrownBy(() -> partners.accept(me, ola, null)).isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("That invitation is gone");
        assertThatThrownBy(() -> partners.accept(adam, me, null)).isInstanceOf(ResourceNotFoundException.class);
        assertThat(partners.household(me).partner()).isNull();
    }

    @Test
    void accept_isNotFound_onceWithdrawnOrDeclined() {
        partners.invite(ola, me, null);
        partners.removeInvitation(ola, me);
        assertThatThrownBy(() -> partners.accept(me, ola, null)).hasMessage("That invitation is gone");

        partners.invite(ola, me, null);
        partners.removeInvitation(me, ola);
        assertThatThrownBy(() -> partners.accept(me, ola, null)).hasMessage("That invitation is gone");
    }

    @Test
    void nobodyHasTwoPartners() {
        household(me, ola);

        assertThatThrownBy(() -> partners.invite(me, adam, null)).hasMessage("You already have a partner. End that first");
        partners.invite(adam, me, null);
        assertThatThrownBy(() -> partners.accept(me, adam, null)).hasMessage("You already have a partner. End that first");
        assertThat(partners.household(me).partner().handle()).isEqualTo("ola");
        assertThat(audience.sees(adam, me)).isFalse();
    }

    @Test
    void inviting_someoneWithAPartner_doesntSaySo() {
        household(me, ola);

        partners.invite(adam, ola, null);

        assertThat(partners.household(adam).invited().partner()).isEqualTo("INVITED");
        assertThat(people.page(adam, "ola").person().partner()).isEqualTo("INVITED");
    }

    @Test
    void accept_withdrawsTheUsersOwnInvitationToSomebodyElse() {
        partners.invite(me, adam, null);
        partners.invite(ola, me, null);

        partners.accept(me, ola, null);

        assertThat(partners.household(adam).invitations()).isEmpty();
        assertThatThrownBy(() -> partners.accept(adam, me, null)).hasMessage("That invitation is gone");
    }

    @Test
    void invite_isOneAtATime_andNotToSomeoneWhoInvitedTheUser() {
        partners.invite(me, ola, null);
        partners.invite(me, ola, null);
        assertThat(partners.household(ola).invitations()).hasSize(1);
        assertThatThrownBy(() -> partners.invite(me, adam, null)).hasMessage("Withdraw your other invitation first");
        assertThatThrownBy(() -> partners.invite(ola, me, null))
                .hasMessage("They already invited you. Answer their invitation");
    }

    @Test
    void invite_refusesYourself_someoneMissing_andAnybodyWithoutAProfile() {
        assertThatThrownBy(() -> partners.invite(me, me, null)).hasMessage("You can't invite yourself");
        assertThatThrownBy(() -> partners.invite(me, UUID.randomUUID(), null)).isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("That person can't be found");
        assertThatThrownBy(() -> partners.invite(UUID.randomUUID(), me, null)).hasMessage("Make your profile first");
    }

    @Test
    void end_isForBothAtOnce_andKeepsFollows() {
        household(me, ola);
        partners.share(me, ola, followerView());
        assertThat(audience.sees(ola, me)).isTrue();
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
        partners.invite(adam, me, null);

        follows.block(ola, me);
        follows.block(me, adam);

        assertThat(partners.household(me).partner()).isNull();
        assertThat(partners.household(me).invitations()).isEmpty();
        assertThat(audience.sees(ola, me)).isFalse();
        assertThatThrownBy(() -> partners.invite(me, ola, null)).hasMessage("That person can't be found");
        assertThatThrownBy(() -> partners.invite(adam, me, null)).hasMessage("That person can't be found");
    }

    @Test
    void theDatabase_refusesASecondPartner() {
        household(me, ola);
        Partnership second = Partnership.invitation(adam, me, LocalDateTime.now());
        second.accept(LocalDateTime.now());

        assertThatThrownBy(() -> partnerships.saveAndFlush(second)).isInstanceOf(DataIntegrityViolationException.class);
    }

    //An IKE and a bank account, and one closed
    private void owns(UUID userId) {
        when(owners.accounts(userId)).thenReturn(List.of(new AccountDTO(IKE, "IKE", "XTB", true, "My IKE")));
        when(owners.bankAccounts(userId)).thenReturn(List.of(
                new BankAccountDTO(BANK, "Shared", "Erste", "PL1", "CURRENT", true),
                new BankAccountDTO(CLOSED, "Old", "Erste", "PL2", "CURRENT", false)));
    }

    private static HouseholdSharingDTO sharing(HouseholdAccountDTO... accounts) {
        return new HouseholdSharingDTO(false, List.of(accounts));
    }

    private static HouseholdSharingDTO followerView() {
        return new HouseholdSharingDTO(true, List.of());
    }

    private void household(UUID inviter, UUID invitee) {
        partners.invite(inviter, invitee, null);
        partners.accept(invitee, inviter, null);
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
