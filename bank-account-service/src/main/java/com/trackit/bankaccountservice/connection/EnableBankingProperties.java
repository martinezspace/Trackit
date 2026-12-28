package com.trackit.bankaccountservice.connection;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param sessionKey     base64 of 32 random bytes, which encrypt stored sessions
 * @param openToEveryone whether anyone can connect a bank. When not, only who already has done it can.
 */
@ConfigurationProperties("enable-banking")
public record EnableBankingProperties(String baseUrl, String appId, String keyPath, String sessionKey,
                                      String redirectUrl, int syncIntervalHours, boolean openToEveryone) {

    public boolean isSetUp() {
        return notBlank(appId) && notBlank(keyPath) && notBlank(sessionKey);
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
