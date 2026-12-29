package com.trackit.investmentservice.config;

import org.springframework.http.client.JdkClientHttpRequestFactory;

import java.net.http.HttpClient;
import java.time.Duration;

//Requests to public registers, which are sometimes slow. Without limits they'd wait forever.
public final class OutsideRequests {

    private OutsideRequests() {
    }

    public static JdkClientHttpRequestFactory factory() {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofSeconds(15));
        return factory;
    }
}
