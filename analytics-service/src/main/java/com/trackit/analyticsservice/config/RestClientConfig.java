package com.trackit.analyticsservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class RestClientConfig {

    // Base URLs are environment-specific — localhost in dev, Docker service name in compose
    @Value("${services.investment.base-url}")
    private String investmentServiceBaseUrl;

    @Value("${services.bank-account.base-url}")
    private String bankAccountServiceBaseUrl;

    @Bean
    public RestClient investmentRestClient() {
        return RestClient.builder()
                .baseUrl(investmentServiceBaseUrl)
                .requestFactory(withTimeouts())
                .build();
    }

    @Bean
    public RestClient bankAccountRestClient() {
        return RestClient.builder()
                .baseUrl(bankAccountServiceBaseUrl)
                .requestFactory(withTimeouts())
                .build();
    }

    // Without these, a service that hangs would block a sync forever
    private static ClientHttpRequestFactory withTimeouts() {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        // Long, because the first request for old exchange rates waits for NBP
        factory.setReadTimeout(Duration.ofMinutes(2));
        return factory;
    }
}