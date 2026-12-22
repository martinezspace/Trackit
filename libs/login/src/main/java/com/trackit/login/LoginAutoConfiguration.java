package com.trackit.login;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.SupplierJwtDecoder;

/** Any service with this module on its classpath gets the filter, so none can forget it. */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableConfigurationProperties(LoginProperties.class)
public class LoginAutoConfiguration {

    @Bean
    FilterRegistrationBean<LoginFilter> loginFilter(LoginProperties properties, ObjectProvider<JwtDecoder> decoder,
                                                    @Value("${internal.key:}") String internalKey) {
        FilterRegistrationBean<LoginFilter> registration = new FilterRegistrationBean<>(
                new LoginFilter(properties, decoder.getIfAvailable(), internalKey));
        //After Spring has set the encoding, and before anything reads the user
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        return registration;
    }

    //The pool's keys are fetched with the first token, so a service also starts while Cognito can't be reached
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty("login.issuer")
    JwtDecoder jwtDecoder(LoginProperties properties) {
        return new SupplierJwtDecoder(() -> {
            NimbusJwtDecoder decoder = NimbusJwtDecoder.withIssuerLocation(properties.issuer()).build();
            decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                    //The signature is checked by the decoder. This adds expiry and who issued it.
                    JwtValidators.createDefaultWithIssuer(properties.issuer()),
                    //Cognito's access tokens name the app here, and not in aud
                    new JwtClaimValidator<String>("client_id", properties.clientId()::equals),
                    //Its ID tokens are for the web app to read, not for getting data
                    new JwtClaimValidator<String>("token_use", "access"::equals)));
            return decoder;
        });
    }
}
