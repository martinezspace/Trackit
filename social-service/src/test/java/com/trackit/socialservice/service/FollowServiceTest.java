package com.trackit.socialservice.service;

import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.model.Block;
import com.trackit.socialservice.model.Follow;
import com.trackit.socialservice.model.FollowStatus;
import com.trackit.socialservice.repository.BlockRepository;
import com.trackit.socialservice.repository.FollowRepository;
import com.trackit.socialservice.repository.PartnershipRepository;
import com.trackit.socialservice.repository.ProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FollowServiceTest {

    @Mock private ProfileRepository profileRepository;
    @Mock private FollowRepository followRepository;
    @Mock private BlockRepository blockRepository;
    @Mock private PartnershipRepository partnershipRepository;
    private FollowService service;

    private final UUID me = UUID.randomUUID();
    private final UUID ola = UUID.randomUUID();
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-20T10:00:00Z"), ZoneId.of("UTC"));

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new FollowService(profileRepository, followRepository, blockRepository, partnershipRepository, clock);
        when(profileRepository.existsById(me)).thenReturn(true);
        when(profileRepository.existsById(ola)).thenReturn(true);
    }

    @Test
    void follow_asksFirst() {
        service.follow(me, ola);

        ArgumentCaptor<Follow> saved = ArgumentCaptor.forClass(Follow.class);
        verify(followRepository).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(FollowStatus.REQUESTED);
        assertThat(saved.getValue().getFolloweeId()).isEqualTo(ola);
        assertThat(saved.getValue().getRequestedAt()).isEqualTo(LocalDateTime.of(2026, 12, 20, 10, 0));
    }

    @Test
    void follow_changesNothing_whenAlreadyFollowingOrAsked() {
        when(followRepository.existsById(new Follow.Key(me, ola))).thenReturn(true);

        service.follow(me, ola);

        verify(followRepository, never()).save(any());
    }

    @Test
    void follow_refuses_withoutAProfile() {
        when(profileRepository.existsById(me)).thenReturn(false);

        assertThatThrownBy(() -> service.follow(me, ola)).isInstanceOf(IllegalStateException.class)
                .hasMessage("Make your profile first");
    }

    @Test
    void follow_refuses_yourself() {
        assertThatThrownBy(() -> service.follow(me, me)).hasMessage("You can't follow yourself");
    }

    @Test
    void follow_cantFindThem_whenEitherBlockedTheOther() {
        when(blockRepository.existsBetween(me, ola)).thenReturn(true);

        assertThatThrownBy(() -> service.follow(me, ola)).isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("That person can't be found");
        verify(followRepository, never()).save(any());
    }

    @Test
    void accept_letsThemFollow() {
        Follow request = Follow.requested(ola, me, LocalDateTime.of(2026, 12, 1, 9, 0));
        when(followRepository.findById(new Follow.Key(ola, me))).thenReturn(Optional.of(request));

        service.accept(me, ola);

        assertThat(request.isAccepted()).isTrue();
        assertThat(request.getAcceptedAt()).isEqualTo(LocalDateTime.of(2026, 12, 20, 10, 0));
    }

    @Test
    void accept_isNotFound_whenTheRequestWasWithdrawn() {
        when(followRepository.findById(new Follow.Key(ola, me))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.accept(me, ola)).hasMessage("That request is gone");
    }

    @Test
    void decline_keepsSomeoneWhoAlreadyFollows() {
        Follow follow = Follow.requested(ola, me, LocalDateTime.of(2026, 12, 1, 9, 0));
        follow.setStatus(FollowStatus.ACCEPTED);
        when(followRepository.findById(new Follow.Key(ola, me))).thenReturn(Optional.of(follow));

        service.decline(me, ola);

        verify(followRepository, never()).delete(any());
    }

    @Test
    void block_endsFollowsBothWays_andThePartnership() {
        service.block(me, ola);

        verify(followRepository).deleteById(new Follow.Key(me, ola));
        verify(followRepository).deleteById(new Follow.Key(ola, me));
        verify(partnershipRepository).deleteBetween(me, ola);
        ArgumentCaptor<Block> saved = ArgumentCaptor.forClass(Block.class);
        verify(blockRepository).save(saved.capture());
        assertThat(saved.getValue().getBlockedId()).isEqualTo(ola);
    }

    @Test
    void block_isAllowed_whenTheyBlockedTheUserFirst() {
        when(blockRepository.existsBetween(me, ola)).thenReturn(true);

        service.block(me, ola);

        verify(blockRepository).save(any());
    }

    @Test
    void block_refuses_yourself() {
        assertThatThrownBy(() -> service.block(me, me)).hasMessage("You can't block yourself");
    }
}
