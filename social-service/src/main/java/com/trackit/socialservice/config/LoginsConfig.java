package com.trackit.socialservice.config;

import com.trackit.socialservice.client.CognitoLogins;
import com.trackit.socialservice.service.Logins;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient;

import java.time.Duration;

@Configuration
public class LoginsConfig {

    //Only the live server may delete logins. Elsewhere the login stays, and starts empty the next time.
    @Bean
    public Logins logins(@Value("${app.delete-logins}") boolean deletes, @Value("${login.issuer:}") String issuer) {
        if (!deletes) return userId -> LoggerFactory.getLogger(Logins.class).info("The login stays, because app.delete-logins is off");

        //https://cognito-idp.eu-north-1.amazonaws.com/eu-north-1_Abc123, where the pool's name starts with its region
        String poolId = issuer.substring(issuer.lastIndexOf('/') + 1);
        if (!poolId.contains("_")) throw new IllegalArgumentException("app.delete-logins needs login.issuer to be a Cognito pool");
        return new CognitoLogins(CognitoIdentityProviderClient.builder()
                .region(Region.of(poolId.substring(0, poolId.indexOf('_'))))
                .overrideConfiguration(limits -> limits.apiCallTimeout(Duration.ofSeconds(20)))
                .build(), poolId);
    }
}
