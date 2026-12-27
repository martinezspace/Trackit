package com.trackit.socialservice.service;

import com.trackit.socialservice.client.MyDataClient;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A user's data from every service, as one download, and deleting all of it. When analytics-service goes online it has
 * to be asked too, because it keeps copies.
 */
@Service
@RequiredArgsConstructor
public class MyDataService {

    private static final Logger log = LoggerFactory.getLogger(MyDataService.class);

    private final MyDataClient others;
    private final ProfileData profile;
    private final Logins logins;
    private final Clock clock;

    /** All of it or nothing, so that a part never passes for everything. */
    public byte[] export(UUID userId) {
        Map<String, Map<String, List<Map<String, Object>>>> data = new LinkedHashMap<>();
        data.put("investments", others.investments(userId));
        data.put("banking", others.banking(userId));
        data.put("profile", profile.export(userId));
        return DataArchive.of(data, clock.instant());
    }

    /**
     * One after another, and the login last. Each part can be deleted again when it's already gone, so when one fails
     * the user is still logged in and can try again. investment-service goes first, as the only one that may refuse.
     */
    public void delete(UUID userId) {
        others.deleteInvestments(userId);
        others.deleteBanking(userId);
        profile.delete(userId);
        logins.delete(userId);
        log.info("A user deleted their account - user: {}", userId);
    }
}
