package com.trackit.bankaccountservice.connection;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

/**
 * The token every request to Enable Banking carries: a JWT signed with the application's private key.
 * One is made for an hour and used until shortly before it ends.
 */
class EnableBankingToken {

    private static final Duration LIFETIME = Duration.ofHours(1);
    private static final Base64.Encoder URL = Base64.getUrlEncoder().withoutPadding();

    private final String appId;
    private final Path keyPath;
    private final Clock clock;
    private String token;
    private Instant renewAt = Instant.MIN;

    EnableBankingToken(String appId, Path keyPath, Clock clock) {
        this.appId = appId;
        this.keyPath = keyPath;
        this.clock = clock;
    }

    synchronized String get() {
        Instant now = clock.instant();
        if (now.isBefore(renewAt)) return token;
        long issued = now.getEpochSecond();
        String header = encode("{\"typ\":\"JWT\",\"alg\":\"RS256\",\"kid\":\"" + appId + "\"}");
        String payload = encode("{\"iss\":\"enablebanking.com\",\"aud\":\"api.enablebanking.com\",\"iat\":" + issued
                + ",\"exp\":" + (issued + LIFETIME.toSeconds()) + "}");
        token = header + "." + payload + "." + sign(header + "." + payload);
        renewAt = now.plus(LIFETIME).minus(Duration.ofMinutes(5));
        return token;
    }

    private String sign(String content) {
        try {
            Signature signature = Signature.getInstance("SHA256withRSA");
            signature.initSign(privateKey());
            signature.update(content.getBytes(StandardCharsets.US_ASCII));
            return URL.encodeToString(signature.sign());
        } catch (GeneralSecurityException | IOException e) {
            //The key's contents never go into the message
            throw new IllegalStateException("The Enable Banking key at enable-banking.key-path can't be used", e);
        }
    }

    //A PKCS #8 PEM file, as enablebanking.com gives it
    private PrivateKey privateKey() throws IOException, GeneralSecurityException {
        String pem = Files.readString(keyPath)
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s", "");
        return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(pem)));
    }

    private static String encode(String json) {
        return URL.encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }
}
