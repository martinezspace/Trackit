package com.trackit.socialservice.config;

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

    @Value("${services.investment.base-url}")
    private String investmentServiceBaseUrl;

    @Value("${services.bank-account.base-url}")
    private String bankAccountServiceBaseUrl;

    //They let this service say whose data it needs only with the key
    @Value("${services.investment.internal-key}")
    private String investmentServiceKey;

    @Value("${services.bank-account.internal-key}")
    private String bankAccountServiceKey;

    @Bean
    public RestClient investmentRestClient() {
        return RestClient.builder().baseUrl(investmentServiceBaseUrl).requestFactory(withTimeouts())
                .defaultHeader("X-Internal-Key", investmentServiceKey).build();
    }

    @Bean
    public RestClient bankAccountRestClient() {
        return RestClient.builder().baseUrl(bankAccountServiceBaseUrl).requestFactory(withTimeouts())
                .defaultHeader("X-Internal-Key", bankAccountServiceKey).build();
    }

    //Someone is waiting for the page, so a service that hangs gives unknown numbers instead
    private static ClientHttpRequestFactory withTimeouts() {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(60));
        return factory;
    }
}
