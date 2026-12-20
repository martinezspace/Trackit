package com.trackit.socialservice.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class ClockConfig {

    //The server's time zone, as the other services keep their times
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
