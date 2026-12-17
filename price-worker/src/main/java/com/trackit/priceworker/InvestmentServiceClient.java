package com.trackit.priceworker;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

/** Asks investment-service which prices it needs, and hands them over. */
public class InvestmentServiceClient {

    private final String address;
    private final String internalKey;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper json = new ObjectMapper().registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    public InvestmentServiceClient(String baseUrl, String internalKey) {
        this.address = baseUrl + "/api/price-updates";
        this.internalKey = internalKey;
    }

    /** The most important ones first. */
    public List<PriceRequest> getDue(String provider) throws IOException, InterruptedException {
        String body = send(request("?provider=" + provider).GET());
        return json.readValue(body, new TypeReference<>() {});
    }

    public void save(PriceUpdate update) throws IOException, InterruptedException {
        send(request("").header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(update))));
    }

    public List<LogoRequest> getDueLogos(String provider) throws IOException, InterruptedException {
        return json.readValue(send(request("/logos?provider=" + provider).GET()), new TypeReference<>() {});
    }

    /** Null remembers that there is none. */
    public void saveLogo(String instrumentId, byte[] image) throws IOException, InterruptedException {
        send(request("/logos/" + instrumentId).header("Content-Type", "image/png")
                .PUT(HttpRequest.BodyPublishers.ofByteArray(image == null ? new byte[0] : image)));
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create(address + path)).header("X-Internal-Key", internalKey)
                .timeout(Duration.ofSeconds(60));
    }

    private String send(HttpRequest.Builder request) throws IOException, InterruptedException {
        HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 300) {
            throw new IOException("investment-service answered " + response.statusCode());
        }
        return response.body();
    }
}
