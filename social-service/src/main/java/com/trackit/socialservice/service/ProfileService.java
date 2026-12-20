package com.trackit.socialservice.service;

import com.trackit.socialservice.dto.ProfileResponseDTO;
import com.trackit.socialservice.dto.ProfileUpdateDTO;
import com.trackit.socialservice.dto.SharingResponseDTO;
import com.trackit.socialservice.dto.SharingUpdateDTO;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.model.FollowStatus;
import com.trackit.socialservice.model.Profile;
import com.trackit.socialservice.model.Sharing;
import com.trackit.socialservice.repository.FollowRepository;
import com.trackit.socialservice.repository.ProfileRepository;
import com.trackit.socialservice.repository.SharingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Pattern;

//The user's own profile and what followers see. Made the first time it's saved.
@Service
@RequiredArgsConstructor
public class ProfileService {

    //Letters without accents, digits, dots and underscores, starting with a letter or digit, so it can follow an @
    private static final Pattern HANDLE = Pattern.compile("[a-z0-9][a-z0-9._]{2,29}");
    static final int LONGEST_NAME = 60;
    static final int LONGEST_BIO = 300;
    static final String TAKEN = "That handle is already taken";

    private final ProfileRepository profileRepository;
    private final SharingRepository sharingRepository;
    private final FollowRepository followRepository;

    public ProfileResponseDTO get(UUID userId) {
        Profile profile = profileRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("You have no profile yet"));
        return toResponse(profile, sharingOf(userId));
    }

    @Transactional
    public ProfileResponseDTO save(UUID userId, ProfileUpdateDTO request) {
        String handle = handleOf(request.handle());
        String name = request.displayName() == null ? "" : request.displayName().strip();
        if (name.isEmpty()) throw new IllegalArgumentException("A name is needed");
        if (name.length() > LONGEST_NAME) throw new IllegalArgumentException("A name can be at most 60 characters");
        String bio = request.bio() == null || request.bio().isBlank() ? null : request.bio().strip();
        if (bio != null && bio.length() > LONGEST_BIO) {
            throw new IllegalArgumentException("A bio can be at most 300 characters");
        }
        profileRepository.findByHandle(handle).filter(other -> !other.getUserId().equals(userId)).ifPresent(other -> {
            throw new IllegalArgumentException(TAKEN);
        });

        Profile profile = profileRepository.findById(userId).orElseGet(() -> {
            Profile made = new Profile();
            made.setUserId(userId);
            return made;
        });
        profile.setHandle(handle);
        profile.setDisplayName(name);
        profile.setBio(bio);
        try {
            profile = profileRepository.saveAndFlush(profile);
        } catch (DataIntegrityViolationException e) {
            //Someone took it at the same moment
            throw new IllegalArgumentException(TAKEN);
        }
        Sharing sharing = sharingRepository.findById(userId).orElseGet(() -> sharingRepository.save(new Sharing(userId)));
        return toResponse(profile, sharing);
    }

    @Transactional
    public ProfileResponseDTO updateSharing(UUID userId, SharingUpdateDTO request) {
        Profile profile = profileRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("You have no profile yet"));
        Sharing sharing = sharingOf(userId);
        apply(request.savingsRate(), sharing::setSavingsRate);
        apply(request.performance(), sharing::setPerformance);
        apply(request.netWorthGrowth(), sharing::setNetWorthGrowth);
        apply(request.portfolioSplit(), sharing::setPortfolioSplit);
        apply(request.portfolioInPosts(), sharing::setPortfolioInPosts);
        apply(request.amountSaved(), sharing::setAmountSaved);
        apply(request.netWorth(), sharing::setNetWorth);
        return toResponse(profile, sharingRepository.save(sharing));
    }

    //"@Ola" is "ola"
    static String handleOf(String text) {
        String handle = text == null ? "" : text.strip().replaceFirst("^@", "").toLowerCase(Locale.ROOT);
        if (!HANDLE.matcher(handle).matches()) {
            throw new IllegalArgumentException("A handle is 3 to 30 letters, digits, dots or underscores");
        }
        return handle;
    }

    //Made with the profile. Without one, nothing is shared, so that a missing row never shares more.
    private Sharing sharingOf(UUID userId) {
        return sharingRepository.findById(userId).orElseGet(() -> nothingShared(userId));
    }

    static Sharing nothingShared(UUID userId) {
        Sharing nothing = new Sharing(userId);
        nothing.setSavingsRate(false);
        nothing.setPerformance(false);
        nothing.setNetWorthGrowth(false);
        nothing.setPortfolioSplit(false);
        return nothing;
    }

    static SharingResponseDTO sharingResponse(Sharing sharing) {
        return new SharingResponseDTO(sharing.isSavingsRate(), sharing.isPerformance(), sharing.isNetWorthGrowth(),
                sharing.isPortfolioSplit(), sharing.isPortfolioInPosts(), sharing.isAmountSaved(),
                sharing.isNetWorth());
    }

    private static void apply(Boolean value, Consumer<Boolean> setter) {
        if (value != null) setter.accept(value);
    }

    private ProfileResponseDTO toResponse(Profile profile, Sharing sharing) {
        UUID id = profile.getUserId();
        return new ProfileResponseDTO(profile.getUserId().toString(), profile.getHandle(), profile.getDisplayName(),
                profile.getBio(), profile.getCreatedAt().toLocalDate().toString(),
                sharingResponse(sharing),
                followRepository.countByFolloweeIdAndStatus(id, FollowStatus.ACCEPTED),
                followRepository.countByFollowerIdAndStatus(id, FollowStatus.ACCEPTED),
                followRepository.countByFolloweeIdAndStatus(id, FollowStatus.REQUESTED));
    }
}
