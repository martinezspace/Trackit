package com.trackit.socialservice.service;

import com.trackit.socialservice.client.OwnerDataClient;
import com.trackit.socialservice.dto.ProfileResponseDTO;
import com.trackit.socialservice.dto.ProfileUpdateDTO;
import com.trackit.socialservice.dto.SharingUpdateDTO;
import com.trackit.socialservice.dto.client.AccountDTO;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.model.Profile;
import com.trackit.socialservice.model.SharedAccount;
import com.trackit.socialservice.model.Sharing;
import com.trackit.socialservice.repository.FollowRepository;
import com.trackit.socialservice.repository.ProfileRepository;
import com.trackit.socialservice.repository.SharedAccountRepository;
import com.trackit.socialservice.repository.SharingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProfileServiceTest {

    @Mock private ProfileRepository profileRepository;
    @Mock private SharingRepository sharingRepository;
    @Mock private FollowRepository followRepository;
    @Mock private SharedAccountRepository sharedAccountRepository;
    @Mock private OwnerDataClient owners;
    @InjectMocks private ProfileService service;

    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        when(profileRepository.saveAndFlush(any())).thenAnswer(call -> {
            Profile profile = call.getArgument(0);
            if (profile.getCreatedAt() == null) profile.setCreatedAt(LocalDateTime.of(2026, 12, 20, 10, 0));
            return profile;
        });
        when(sharingRepository.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void save_makesTheProfile_withPercentagesSharedAndAmountsNot() {
        when(profileRepository.findByHandle("marcin.p")).thenReturn(Optional.empty());
        when(profileRepository.findById(userId)).thenReturn(Optional.empty());
        when(sharingRepository.findById(userId)).thenReturn(Optional.empty());

        ProfileResponseDTO saved = service.save(userId, new ProfileUpdateDTO(" @Marcin.P ", " Marcin ", "  "));

        assertThat(saved.handle()).isEqualTo("marcin.p");
        assertThat(saved.displayName()).isEqualTo("Marcin");
        assertThat(saved.bio()).isNull();
        assertThat(saved.createdAt()).isEqualTo("2026-12-20");
        assertThat(saved.sharing().savingsRate()).isTrue();
        assertThat(saved.sharing().portfolioInPosts()).isFalse();
        assertThat(saved.sharing().amountSaved()).isFalse();
        assertThat(saved.sharing().netWorth()).isFalse();
    }

    @Test
    void save_refuses_whenTheHandleIsSomeoneElses() {
        Profile other = profile(UUID.randomUUID(), "ola");
        when(profileRepository.findByHandle("ola")).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> service.save(userId, new ProfileUpdateDTO("OLA", "Marcin", null)))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("That handle is already taken");
        verify(profileRepository, never()).saveAndFlush(any());
    }

    @Test
    void save_keepsTheUsersOwnHandle() {
        Profile mine = profile(userId, "marcin");
        when(profileRepository.findByHandle("marcin")).thenReturn(Optional.of(mine));
        when(profileRepository.findById(userId)).thenReturn(Optional.of(mine));
        when(sharingRepository.findById(userId)).thenReturn(Optional.of(new Sharing(userId)));

        assertThat(service.save(userId, new ProfileUpdateDTO("marcin", "Marcin P.", "Hi")).displayName())
                .isEqualTo("Marcin P.");
    }

    @Test
    void save_refuses_whenSomeoneTakesTheHandleAtTheSameMoment() {
        when(profileRepository.findByHandle("marcin")).thenReturn(Optional.empty());
        when(profileRepository.findById(userId)).thenReturn(Optional.empty());
        doThrow(new DataIntegrityViolationException("unique")).when(profileRepository).saveAndFlush(any());

        assertThatThrownBy(() -> service.save(userId, new ProfileUpdateDTO("marcin", "Marcin", null)))
                .hasMessage("That handle is already taken");
    }

    @Test
    void save_refusesWhatBreaksTheRules() {
        assertThatThrownBy(() -> service.save(userId, new ProfileUpdateDTO("ab", "Marcin", null)))
                .hasMessage("A handle is 3 to 30 letters, digits, dots or underscores");
        assertThatThrownBy(() -> service.save(userId, new ProfileUpdateDTO("żaba", "Marcin", null)))
                .hasMessage("A handle is 3 to 30 letters, digits, dots or underscores");
        assertThatThrownBy(() -> service.save(userId, new ProfileUpdateDTO("_marcin", "Marcin", null)))
                .hasMessage("A handle is 3 to 30 letters, digits, dots or underscores");
        assertThatThrownBy(() -> service.save(userId, new ProfileUpdateDTO("marcin", " ", null)))
                .hasMessage("A name is needed");
        assertThatThrownBy(() -> service.save(userId, new ProfileUpdateDTO("marcin", "M".repeat(61), null)))
                .hasMessage("A name can be at most 60 characters");
        assertThatThrownBy(() -> service.save(userId, new ProfileUpdateDTO("marcin", "Marcin", "b".repeat(301))))
                .hasMessage("A bio can be at most 300 characters");
    }

    @Test
    void updateSharing_changesOnlyTheSwitchesGiven() {
        when(profileRepository.findById(userId)).thenReturn(Optional.of(profile(userId, "marcin")));
        when(sharingRepository.findById(userId)).thenReturn(Optional.of(new Sharing(userId)));

        ProfileResponseDTO changed = service.updateSharing(userId,
                new SharingUpdateDTO(false, null, null, null, true, null));

        assertThat(changed.sharing().savingsRate()).isFalse();
        assertThat(changed.sharing().performance()).isTrue();
        assertThat(changed.sharing().amountSaved()).isTrue();
        assertThat(changed.sharing().netWorth()).isFalse();
    }

    @Test
    void get_isNotFound_beforeTheProfileIsMade() {
        when(profileRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(userId)).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void get_sharesNothing_whenTheSwitchesAreMissing() {
        when(profileRepository.findById(userId)).thenReturn(Optional.of(profile(userId, "marcin")));
        when(sharingRepository.findById(userId)).thenReturn(Optional.empty());

        ProfileResponseDTO profile = service.get(userId);

        assertThat(profile.sharing()).extracting("savingsRate", "performance", "netWorthGrowth")
                .containsOnly(false);
    }

    @Test
    void shareAccount_savesAnOpenAccountOfTheirOwn_underItsPublicName() {
        UUID ike = UUID.randomUUID();
        when(profileRepository.findById(userId)).thenReturn(Optional.of(profile(userId, "marcin")));
        when(owners.accounts(userId)).thenReturn(List.of(new AccountDTO(ike, "IKE", "XTB", true, "My XTB")));
        when(sharedAccountRepository.findById(any())).thenReturn(Optional.empty());

        service.shareAccount(userId, ike, "  Long term ");

        ArgumentCaptor<SharedAccount> saved = ArgumentCaptor.forClass(SharedAccount.class);
        verify(sharedAccountRepository).save(saved.capture());
        assertThat(saved.getValue()).extracting(SharedAccount::getAccountId, SharedAccount::getPublicName)
                .containsExactly(ike, "Long term");
    }

    @Test
    void shareAccount_refusesSomeoneElsesOrAClosedOne_andALongName() {
        UUID closed = UUID.randomUUID();
        when(profileRepository.findById(userId)).thenReturn(Optional.of(profile(userId, "marcin")));
        when(owners.accounts(userId)).thenReturn(List.of(new AccountDTO(closed, "IKE", "XTB", false, "My XTB")));

        assertThatThrownBy(() -> service.shareAccount(userId, closed, null))
                .isInstanceOf(ResourceNotFoundException.class).hasMessage("That account can't be found");
        assertThatThrownBy(() -> service.shareAccount(userId, UUID.randomUUID(), null))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.shareAccount(userId, closed, "x".repeat(41)))
                .hasMessage("A public name can be at most 40 characters");
        verify(sharedAccountRepository, never()).save(any());
    }

    private static Profile profile(UUID id, String handle) {
        Profile profile = new Profile();
        profile.setUserId(id);
        profile.setHandle(handle);
        profile.setDisplayName(handle);
        profile.setCreatedAt(LocalDateTime.of(2026, 1, 1, 0, 0));
        return profile;
    }
}
