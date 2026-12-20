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

    @Bean
    public RestClient investmentRestClient() {
        return RestClient.builder().baseUrl(investmentServiceBaseUrl).requestFactory(withTimeouts()).build();
    }

    @Bean
    public RestClient bankAccountRestClient() {
        return RestClient.builder().baseUrl(bankAccountServiceBaseUrl).requestFactory(withTimeouts()).build();
    }

    //Someone is waiting for the page, so a service that hangs gives unknown numbers instead
    private static ClientHttpRequestFactory withTimeouts() {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(60));
        return factory;
    }
}
