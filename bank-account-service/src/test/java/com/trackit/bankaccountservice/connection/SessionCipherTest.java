package com.trackit.bankaccountservice.connection;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SessionCipherTest {

    private static SessionCipher cipher(String key) {
        return new SessionCipher(new EnableBankingProperties("http://x", "app", "/key.pem", key, "http://x", 6, true));
    }

    private final SessionCipher cipher = cipher("MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=");

    @Test
    void decrypt_givesBackTheSession_whichIsntStoredReadably() {
        String stored = cipher.encrypt("session-123");

        assertThat(stored).doesNotContain("session-123");
        assertThat(cipher.encrypt("session-123")).isNotEqualTo(stored);
        assertThat(cipher.decrypt(stored)).isEqualTo("session-123");
    }

    @Test
    void decrypt_withAnotherKey_asksToConnectAgain() {
        String stored = cipher.encrypt("session-123");

        assertThatThrownBy(() -> cipher("ZmVkY2JhOTg3NjU0MzIxMGZlZGNiYTk4NzY1NDMyMTA=").decrypt(stored))
                .isInstanceOfSatisfying(ProviderException.class, e -> assertThat(e.sessionEnded()).isTrue());
    }
}
