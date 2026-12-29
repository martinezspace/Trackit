package com.trackit.investmentservice.bonds;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Collection;
import java.util.Optional;

//What the Ministry of Finance publishes about savings bonds, around the 10th of each month. Free and without a key.
//https://dane.gov.pl/pl/dataset/805
@Component
public class MinistryClient {

    private static final int DATASET = 805;

    private final RestClient restClient;
    private final String host;

    @Autowired
    public MinistryClient(@Value("${bonds.data-url}") String baseUrl) {
        this(RestClient.builder().requestFactory(requestFactory()), baseUrl);
    }

    MinistryClient(RestClient.Builder builder, String baseUrl) {
        this.restClient = builder.baseUrl(baseUrl).build();
        this.host = URI.create(baseUrl).getHost();
    }

    //The newest file's address, which changes with every month
    public Optional<String> findFile() {
        JsonNode answer = restClient.get().uri("/datasets/{id}/resources", DATASET).retrieve().body(JsonNode.class);
        if (answer == null) return Optional.empty();
        for (JsonNode resource : answer.path("data")) {
            String link = resource.path("attributes").path("link").asString("");
            //Nothing is loaded from anywhere else, whatever the answer says
            if (link.endsWith(".xls") && host.equals(URI.create(link).getHost())) return Optional.of(link);
        }
        return Optional.empty();
    }

    public Collection<BondSeries> load(String address) throws IOException {
        byte[] file = restClient.get().uri(URI.create(address)).retrieve().body(byte[].class);
        if (file == null) throw new IOException("An empty answer");
        return BondFile.read(new ByteArrayInputStream(file));
    }

    private static JdkClientHttpRequestFactory requestFactory() {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(30));
        return factory;
    }
}
