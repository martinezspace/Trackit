package com.trackit.bankaccountservice.fx;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

//Asks investment-service for the NBP rates it keeps. Without an answer, amounts in other currencies are unknown,
//never guessed.
@Slf4j
@Component
public class RatesClient {

    private final RestClient client;
    private final String internalKey;

    public RatesClient(@Value("${services.investment.base-url}") String baseUrl,
                       @Value("${services.investment.internal-key}") String internalKey) {
        this.client = RestClient.builder().baseUrl(baseUrl).build();
        this.internalKey = internalKey;
    }

    public Rates since(LocalDate since) {
        try {
            List<RateDTO> rates = client.get()
                    .uri("/api/fx-rates?since={since}", since)
                    .header("X-Internal-Key", internalKey)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            return new Rates(rates == null ? List.of() : rates.stream()
                    .map(rate -> new Rates.Rate(rate.currency(), LocalDate.parse(rate.date()),
                            new BigDecimal(rate.plnRate())))
                    .toList());
        } catch (RestClientException | IllegalArgumentException | DateTimeParseException e) {
            log.warn("Exchange rates couldn't be fetched from investment-service: {}", e.getClass().getSimpleName());
            return Rates.none();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RateDTO(String currency, String date, String plnRate) {}
}
