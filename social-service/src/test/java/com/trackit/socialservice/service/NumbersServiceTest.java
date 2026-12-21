package com.trackit.socialservice.service;

import com.trackit.socialservice.dto.client.PortfolioDTO;
import com.trackit.socialservice.dto.HoldingShareResponseDTO;
import com.trackit.socialservice.dto.AccountNumbersResponseDTO;
import com.trackit.socialservice.client.OwnerDataClient;
import com.trackit.socialservice.dto.PersonNumbersResponseDTO;
import com.trackit.socialservice.dto.ReturnsResponseDTO;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.model.Follow;
import com.trackit.socialservice.model.FollowStatus;
import com.trackit.socialservice.model.Profile;
import com.trackit.socialservice.model.Sharing;
import com.trackit.socialservice.repository.BlockRepository;
import com.trackit.socialservice.repository.FollowRepository;
import com.trackit.socialservice.repository.HouseholdSharingRepository;
import com.trackit.socialservice.repository.PartnershipRepository;
import com.trackit.socialservice.repository.ProfileRepository;
import com.trackit.socialservice.repository.SharingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.web.client.ResourceAccessException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.tuple;
import static com.trackit.socialservice.service.ProfileNumbersTest.END;
import static com.trackit.socialservice.service.ProfileNumbersTest.START;
import static com.trackit.socialservice.service.ProfileNumbersTest.balances;
import static com.trackit.socialservice.service.ProfileNumbersTest.flow;
import static com.trackit.socialservice.service.ProfileNumbersTest.holding;
import static com.trackit.socialservice.service.ProfileNumbersTest.performance;
import static com.trackit.socialservice.service.ProfileNumbersTest.portfolio;
import static com.trackit.socialservice.service.ProfileNumbersTest.summary;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class NumbersServiceTest {

    @Mock private ProfileRepository profileRepository;
    @Mock private SharingRepository sharingRepository;
    @Mock private FollowRepository followRepository;
    @Mock private BlockRepository blockRepository;
    @Mock private PartnershipRepository partnershipRepository;
    @Mock private HouseholdSharingRepository householdSharingRepository;
    @Mock private OwnerDataClient owners;
    @Mock private AccountSharing accountSharing;
    private NumbersService service;

    private final UUID ike = UUID.randomUUID();

    private final UUID me = UUID.randomUUID();
    private final UUID ola = UUID.randomUUID();
    private final Sharing sharing = new Sharing(ola);

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        Clock clock = Clock.fixed(Instant.parse("2026-12-20T10:00:00Z"), ZoneId.of("UTC"));
        service = new NumbersService(profileRepository, sharingRepository,
                new Audience(followRepository, partnershipRepository, householdSharingRepository), blockRepository,
                accountSharing, owners, clock);
        Profile profile = new Profile();
        profile.setUserId(ola);
        profile.setHandle("ola");
        when(profileRepository.findByHandle("ola")).thenReturn(Optional.of(profile));
        when(sharingRepository.findById(ola)).thenReturn(Optional.of(sharing));
        when(accountSharing.openOf(ola)).thenReturn(List.of(new AccountSharing.Shared(ike, "IKE", "XTB", null)));
        when(owners.portfolio(ola, null, null, "PLN")).thenReturn(new PortfolioDTO(
                performance("12000", "1000", "1000"),
                List.of(new PortfolioDTO.Day(START, null, null), new PortfolioDTO.Day(END, null, null)),
                List.of(new PortfolioDTO.Account(ike, performance("3000", "0", "0"),
                                List.of(holding("i1", "Apple", "3000")), null),
                        new PortfolioDTO.Account(UUID.randomUUID(), performance("9000", "0", "0"),
                                List.of(holding("i2", "Vanguard", "9000")), null))));
        when(owners.portfolio(ola, null, null, "PLN", List.of(ike))).thenReturn(
                portfolio("3000", "0", "0", List.of(holding("i1", "Apple", "3000"))));
        when(owners.bankSummary(ola, START, END, "PLN")).thenReturn(summary(flow("INCOME", "INBOUND", "10000"),
                flow("SPENDING", "OUTBOUND", "7500")));
        when(owners.bankBalances(ola, START, END, "PLN")).thenReturn(balances("5000", "6000"));
    }

    private void following(FollowStatus status) {
        Follow follow = Follow.requested(me, ola, LocalDateTime.of(2026, 12, 1, 0, 0));
        follow.setStatus(status);
        when(followRepository.findById(new Follow.Key(me, ola))).thenReturn(Optional.of(follow));
    }

    @Test
    void numbers_showsAFollowerOnlyWhatIsShared() {
        following(FollowStatus.ACCEPTED);

        PersonNumbersResponseDTO numbers = service.numbers(me, "ola", null, null, null);

        assertThat(numbers.savingsRate()).isEqualTo("0.250");
        assertThat(numbers.performance().returnPct()).isEqualTo("8.00");
        assertThat(numbers.netWorthGrowth()).isEqualTo("20.00");
        AccountNumbersResponseDTO account = numbers.accounts().getFirst();
        assertThat(numbers.accounts()).hasSize(1);
        assertThat(account.accountType()).isEqualTo("IKE");
        assertThat(account.holdings()).extracting(HoldingShareResponseDTO::name, HoldingShareResponseDTO::share)
                .containsExactly(tuple("Apple", "1.000"));
        assertThat(account.performance().returnPct()).isEqualTo("8.00");
        assertThat(numbers.amountSaved()).isNull();
        assertThat(numbers.netWorth()).isNull();
        assertThat(numbers.from()).isEqualTo("2026-01-01");
    }

    @Test
    void numbers_showsAPartnerWhatFollowersSee_whenTheyWereLet() {
        when(householdSharingRepository.showsFollowerView(ola, me)).thenReturn(true);

        PersonNumbersResponseDTO numbers = service.numbers(me, "ola", null, null, null);

        assertThat(numbers.savingsRate()).isEqualTo("0.250");
        assertThat(numbers.accounts()).hasSize(1);
        assertThat(numbers.amountSaved()).isNull();
        assertThat(numbers.netWorth()).isNull();
    }

    @Test
    void numbers_showsAmounts_onlyWhenTheyAreShared() {
        following(FollowStatus.ACCEPTED);
        sharing.setAmountSaved(true);
        sharing.setNetWorth(true);

        PersonNumbersResponseDTO numbers = service.numbers(me, "ola", null, null, "pln");

        assertThat(numbers.amountSaved()).isEqualTo("2500");
        assertThat(numbers.netWorth()).isEqualTo("18000");
    }

    @Test
    void numbers_leaveOutAccountsNotShared_andTheirReturns_whenReturnsArent() {
        following(FollowStatus.ACCEPTED);
        sharing.setPerformance(false);
        when(accountSharing.openOf(ola)).thenReturn(List.of());

        PersonNumbersResponseDTO numbers = service.numbers(me, "ola", null, null, null);

        assertThat(numbers.accounts()).isEmpty();
        assertThat(numbers.performance()).isEqualTo(ReturnsResponseDTO.NONE);
        verify(owners, never()).portfolio(any(), any(), any(), any(), any());
    }

    @Test
    void numbers_showAnAccountsReturn_onlyWhenReturnsAreShared() {
        following(FollowStatus.ACCEPTED);
        sharing.setPerformance(false);

        PersonNumbersResponseDTO numbers = service.numbers(me, "ola", null, null, null);

        assertThat(numbers.accounts().getFirst().performance()).isEqualTo(ReturnsResponseDTO.NONE);
        assertThat(numbers.accounts().getFirst().holdings()).hasSize(1);
    }

    @Test
    void numbers_asksNothingOfTheBank_whenNothingFromItIsShared() {
        following(FollowStatus.ACCEPTED);
        sharing.setSavingsRate(false);
        sharing.setNetWorthGrowth(false);

        PersonNumbersResponseDTO numbers = service.numbers(me, "ola", null, null, null);

        assertThat(numbers.savingsRate()).isNull();
        verify(owners, never()).bankSummary(any(), any(), any(), any());
        verify(owners, never()).bankBalances(any(), any(), any(), any());
    }

    @Test
    void numbers_asksNothing_whenNothingIsShared() {
        following(FollowStatus.ACCEPTED);
        when(sharingRepository.findById(ola)).thenReturn(Optional.empty());
        when(accountSharing.openOf(ola)).thenReturn(List.of());

        PersonNumbersResponseDTO numbers = service.numbers(me, "ola", null, null, null);

        assertThat(numbers.sharing().savingsRate()).isFalse();
        assertThat(numbers.performance()).isEqualTo(ReturnsResponseDTO.NONE);
        verifyNoInteractions(owners);
    }

    @Test
    void numbers_areUnknown_whenAServiceCantBeReached() {
        following(FollowStatus.ACCEPTED);
        when(owners.bankBalances(ola, START, END, "PLN")).thenThrow(new ResourceAccessException("down"));

        PersonNumbersResponseDTO numbers = service.numbers(me, "ola", null, null, null);

        assertThat(numbers.netWorthGrowth()).isNull();
        assertThat(numbers.savingsRate()).isEqualTo("0.250");
    }

    @Test
    void numbers_areRefused_toSomeoneWhoseRequestWaitsOrWhoDoesntFollow() {
        following(FollowStatus.REQUESTED);
        assertThatThrownBy(() -> service.numbers(me, "ola", null, null, null))
                .isInstanceOf(ResourceNotFoundException.class).hasMessage("Only their followers see their numbers");

        when(followRepository.findById(new Follow.Key(me, ola))).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.numbers(me, "ola", null, null, null))
                .hasMessage("Only their followers see their numbers");
        verifyNoInteractions(owners);
    }

    @Test
    void numbers_cantFindThem_whenEitherBlockedTheOther() {
        following(FollowStatus.ACCEPTED);
        when(blockRepository.existsBetween(me, ola)).thenReturn(true);

        assertThatThrownBy(() -> service.numbers(me, "ola", null, null, null))
                .hasMessage("That person can't be found");
        verifyNoInteractions(owners);
    }

    @Test
    void numbers_areShownToTheOwner() {
        assertThat(service.numbers(ola, "ola", null, null, null).savingsRate()).isEqualTo("0.250");
    }

    @Test
    void numbers_refuseAnotherCurrency() {
        assertThatThrownBy(() -> service.numbers(ola, "ola", null, null, "GBP"))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("The main currency is PLN, EUR or USD");
    }

    @Test
    void numbers_coverWhatWasAsked_withoutInvestments() {
        when(owners.portfolio(ola, LocalDate.of(2026, 6, 1), null, "PLN")).thenReturn(null);

        PersonNumbersResponseDTO numbers = service.numbers(ola, "ola", LocalDate.of(2026, 6, 1), null, null);

        assertThat(numbers.from()).isEqualTo("2026-06-01");
        assertThat(numbers.to()).isEqualTo("2026-12-20");
    }
}
