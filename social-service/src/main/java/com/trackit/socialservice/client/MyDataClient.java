package com.trackit.socialservice.client;

import com.trackit.socialservice.exception.UnavailableException;
import lombok.RequiredArgsConstructor;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Everything the other services keep about a user, to give to them or to remove. */
@Component
@RequiredArgsConstructor
public class MyDataClient {

    public static final String NOT_COLLECTED = "Your data can't be collected right now. Try again in a moment.";
    public static final String NOT_DELETED = "Not everything could be deleted. Try again in a moment.";

    private static final ParameterizedTypeReference<Map<String, List<Map<String, Object>>>> TABLES = new ParameterizedTypeReference<>() {};

    private final RestClient investmentRestClient;
    private final RestClient bankAccountRestClient;

    public Map<String, List<Map<String, Object>>> investments(UUID userId) {
        return export(investmentRestClient, userId);
    }

    public Map<String, List<Map<String, Object>>> banking(UUID userId) {
        return export(bankAccountRestClient, userId);
    }

    /** Refused with a reason for the user while an import runs. */
    public void deleteInvestments(UUID userId) {
        delete(investmentRestClient, userId);
    }

    public void deleteBanking(UUID userId) {
        delete(bankAccountRestClient, userId);
    }

    private static Map<String, List<Map<String, Object>>> export(RestClient service, UUID userId) {
        try {
            return service.get().uri("/api/my-data").header("X-User-Id", userId.toString()).retrieve().body(TABLES);
        } catch (RestClientException e) {
            throw new UnavailableException(NOT_COLLECTED);
        }
    }

    private static void delete(RestClient service, UUID userId) {
        try {
            service.delete().uri("/api/my-data").header("X-User-Id", userId.toString()).retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.BadRequest e) {
            throw new IllegalStateException(reasonOf(e));
        } catch (RestClientException e) {
            throw new UnavailableException(NOT_DELETED);
        }
    }

    private static String reasonOf(HttpClientErrorException refused) {
        Map<?, ?> body = refused.getResponseBodyAs(Map.class);
        return body != null && body.get("error") instanceof String reason ? reason : NOT_DELETED;
    }
}
