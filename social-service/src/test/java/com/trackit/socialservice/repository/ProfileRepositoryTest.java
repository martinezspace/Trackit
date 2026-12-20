package com.trackit.socialservice.repository;

import com.trackit.socialservice.model.Profile;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class ProfileRepositoryTest {

    @Autowired private ProfileRepository repository;

    @Test
    void save_refusesAHandleThatIsTaken() {
        repository.saveAndFlush(profile("ola"));

        assertThatThrownBy(() -> repository.saveAndFlush(profile("ola")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void save_refusesAHandleWithCapitals_soThatOneCantBeTakenTwice() {
        assertThatThrownBy(() -> repository.saveAndFlush(profile("Ola")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void findByHandle_findsTheProfile() {
        Profile saved = repository.saveAndFlush(profile("kasia"));

        assertThat(repository.findByHandle("kasia")).get().extracting(Profile::getUserId).isEqualTo(saved.getUserId());
    }

    private static Profile profile(String handle) {
        Profile profile = new Profile();
        profile.setUserId(UUID.randomUUID());
        profile.setHandle(handle);
        profile.setDisplayName(handle);
        return profile;
    }
}
