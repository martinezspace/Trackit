package com.trackit.socialservice.service;

import com.trackit.socialservice.client.OwnerDataClient;
import com.trackit.socialservice.config.ClockConfig;
import com.trackit.socialservice.model.Partnership;
import com.trackit.socialservice.model.Profile;
import com.trackit.socialservice.repository.BlockRepository;
import com.trackit.socialservice.repository.PartnershipRepository;
import com.trackit.socialservice.repository.ProfileRepository;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

//Two things done at the same moment, each really saved. In a database of its own, because nothing is rolled back.
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@TestPropertySource(properties = "spring.datasource.url="
        + "jdbc:tc:postgresql:16-alpine:///partners?TC_TMPFS=/var/lib/postgresql/data:rw")
@Import({PartnerService.class, HouseholdChoices.class, PeopleService.class, Audience.class, FollowService.class, ClockConfig.class})
class PartnersAtOnceTest {

    @Autowired private PartnerService partners;
    @MockitoBean private OwnerDataClient owners;
    @Autowired private FollowService follows;
    @Autowired private ProfileRepository profiles;
    @Autowired private PartnershipRepository partnerships;
    @Autowired private BlockRepository blocks;

    @RepeatedTest(5)
    void accepting_twoInvitationsAtOnce_givesOnePartner() throws Exception {
        UUID me = profile();
        UUID ola = profile();
        UUID adam = profile();
        partners.invite(ola, me, null);
        partners.invite(adam, me, null);

        List<String> refused = atOnce(() -> partners.accept(me, ola, null), () -> partners.accept(me, adam, null));

        assertThat(refused).containsExactly(PartnerService.HAS_PARTNER);
        assertThat(partnerships.involving(me)).filteredOn(Partnership::isAccepted).hasSize(1);
    }

    @RepeatedTest(5)
    void inviting_eachOtherAtOnce_leavesOneInvitation() throws Exception {
        UUID me = profile();
        UUID ola = profile();

        List<String> refused = atOnce(() -> partners.invite(me, ola, null), () -> partners.invite(ola, me, null));

        assertThat(refused).containsExactly(PartnerService.INVITED_YOU);
        assertThat(partnerships.involving(me)).hasSize(1);
    }

    @RepeatedTest(5)
    void blocking_whileTheOtherAccepts_leavesNoPartnership() throws Exception {
        UUID me = profile();
        UUID ola = profile();
        partners.invite(me, ola, null);

        List<String> refused = atOnce(() -> follows.block(me, ola), () -> partners.accept(ola, me, null));

        assertThat(refused).isSubsetOf(PartnerService.GONE);
        assertThat(blocks.existsBetween(me, ola)).isTrue();
        assertThat(partnerships.involving(me)).isEmpty();
    }

    //What each was refused with
    private static List<String> atOnce(Runnable first, Runnable second) throws Exception {
        CyclicBarrier start = new CyclicBarrier(2);
        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            List<Future<String>> answers = pool.invokeAll(Stream.of(first, second).map(action ->
                    (Callable<String>) () -> {
                        start.await();
                        try {
                            action.run();
                            return "";
                        } catch (RuntimeException refusal) {
                            return refusal.getMessage();
                        }
                    }).toList());
            return List.of(answers.get(0).get(), answers.get(1).get()).stream().filter(each -> !each.isEmpty()).toList();
        }
    }

    private UUID profile() {
        Profile profile = new Profile();
        profile.setUserId(UUID.randomUUID());
        profile.setHandle(UUID.randomUUID().toString().replace("-", "").substring(0, 20));
        profile.setDisplayName("Someone");
        return profiles.saveAndFlush(profile).getUserId();
    }
}
