package com.trackit.bankaccountservice.connection;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param sessionKey base64 of 32 random bytes, which encrypt stored sessions
 */
@ConfigurationProperties("enable-banking")
public record EnableBankingProperties(String baseUrl, String appId, String keyPath, String sessionKey,
                                      String redirectUrl, int syncIntervalHours) {

    public boolean isSetUp() {
        return notBlank(appId) && notBlank(keyPath) && notBlank(sessionKey);
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
