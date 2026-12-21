package com.trackit.socialservice.service;

import com.trackit.socialservice.client.OwnerDataClient;
import com.trackit.socialservice.dto.ProfileResponseDTO;
import com.trackit.socialservice.dto.ProfileUpdateDTO;
import com.trackit.socialservice.dto.SharedAccountResponseDTO;
import com.trackit.socialservice.dto.SharingResponseDTO;
import com.trackit.socialservice.dto.SharingUpdateDTO;
import com.trackit.socialservice.dto.client.AccountDTO;
import com.trackit.socialservice.exception.ResourceNotFoundException;
import com.trackit.socialservice.model.FollowStatus;
import com.trackit.socialservice.model.Profile;
import com.trackit.socialservice.model.SharedAccount;
import com.trackit.socialservice.model.Sharing;
import com.trackit.socialservice.repository.FollowRepository;
import com.trackit.socialservice.repository.ProfileRepository;
import com.trackit.socialservice.repository.SharedAccountRepository;
import com.trackit.socialservice.repository.SharingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;

import java.util.List;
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
    static final int LONGEST_PUBLIC_NAME = 40;
    static final String UNREADABLE = "Your accounts can't be read right now. Try again in a moment.";
    static final String NO_ACCOUNT = "That account can't be found";

    private final ProfileRepository profileRepository;
    private final SharingRepository sharingRepository;
    private final FollowRepository followRepository;
    private final SharedAccountRepository sharedAccountRepository;
    private final OwnerDataClient owners;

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
        apply(request.portfolioInPosts(), sharing::setPortfolioInPosts);
        apply(request.amountSaved(), sharing::setAmountSaved);
        apply(request.netWorth(), sharing::setNetWorth);
        return toResponse(profile, sharingRepository.save(sharing));
    }

    /**
     * Shares one of the user's open investment accounts with their followers, or renames one that's shared. Only an
     * account investment-service says is theirs and open, so that nobody shares what isn't theirs.
     */
    @Transactional
    public ProfileResponseDTO shareAccount(UUID userId, UUID accountId, String publicName) {
        Profile profile = profileRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("You have no profile yet"));
        String name = publicName == null || publicName.isBlank() ? null : publicName.strip();
        if (name != null && name.length() > LONGEST_PUBLIC_NAME) {
            throw new IllegalArgumentException("A public name can be at most 40 characters");
        }
        List<AccountDTO> accounts;
        try {
            accounts = owners.accounts(userId);
        } catch (RestClientException e) {
            throw new IllegalStateException(UNREADABLE);
        }
        boolean open = accounts != null && accounts.stream()
                .anyMatch(account -> account.id().equals(accountId) && account.active());
        if (!open) throw new ResourceNotFoundException(NO_ACCOUNT);
        SharedAccount shared = sharedAccountRepository.findById(new SharedAccount.Key(userId, accountId))
                .orElseGet(() -> new SharedAccount(userId, accountId));
        shared.setPublicName(name);
        sharedAccountRepository.save(shared);
        return toResponse(profile, sharingOf(userId));
    }

    //Followers stop seeing it. Posts already written about it stay.
    @Transactional
    public ProfileResponseDTO stopSharingAccount(UUID userId, UUID accountId) {
        Profile profile = profileRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("You have no profile yet"));
        sharedAccountRepository.deleteById(new SharedAccount.Key(userId, accountId));
        return toResponse(profile, sharingOf(userId));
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
        return nothing;
    }

    static SharingResponseDTO sharingResponse(Sharing sharing) {
        return new SharingResponseDTO(sharing.isSavingsRate(), sharing.isPerformance(), sharing.isNetWorthGrowth(),
                sharing.isPortfolioInPosts(), sharing.isAmountSaved(),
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
                sharedAccountRepository.findByUserIdOrderBySharedAt(id).stream()
                        .map(shared -> new SharedAccountResponseDTO(shared.getAccountId().toString(),
                                shared.getPublicName()))
                        .toList(),
                followRepository.countByFolloweeIdAndStatus(id, FollowStatus.ACCEPTED),
                followRepository.countByFollowerIdAndStatus(id, FollowStatus.ACCEPTED),
                followRepository.countByFolloweeIdAndStatus(id, FollowStatus.REQUESTED));
    }
}
