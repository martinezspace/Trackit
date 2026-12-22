package com.trackit.login;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * @param issuer      address of the Cognito user pool, which signs the tokens
 * @param clientId    the web app's client in that pool. Tokens made for another app aren't accepted.
 * @param testUsers   while there's no issuer, believe the X-User-Id header. Only for your own machine.
 * @param openDocs    show the API's description without logging in. Only for your own machine.
 * @param publicPaths what a browser asks for without a token, such as pictures. The user is unknown there.
 */
@ConfigurationProperties("login")
public record LoginProperties(String issuer, String clientId, boolean testUsers, boolean openDocs,
                              List<String> publicPaths) {

    public LoginProperties {
        publicPaths = publicPaths == null ? List.of() : List.copyOf(publicPaths);
        if (isBlank(issuer) && !testUsers) {
            throw new IllegalArgumentException("Set login.issuer and login.client-id, or nobody can log in");
        }
        if (!isBlank(issuer) && isBlank(clientId)) {
            throw new IllegalArgumentException("Set login.client-id, or tokens made for other apps would be accepted");
        }
    }

    public boolean usesTokens() {
        return !isBlank(issuer);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
