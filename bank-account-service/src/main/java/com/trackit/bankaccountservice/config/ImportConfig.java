package com.trackit.bankaccountservice.config;

import com.trackit.tables.SavedMatches;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class ImportConfig {

    @Bean
    public SavedMatches savedMatches(JdbcClient jdbc, JsonMapper json) {
        return new SavedMatches(jdbc, json);
    }
}
