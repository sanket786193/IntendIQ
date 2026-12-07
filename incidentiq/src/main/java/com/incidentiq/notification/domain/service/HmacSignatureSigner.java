package com.incidentiq.notification.domain.service;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Generates deterministic HMAC-SHA256 webhook signatures over {@code "<epochSeconds>.<payload>"}.
 */
public final class HmacSignatureSigner {

    private HmacSignatureSigner() {
    }

    public static String sign(String secret, long epochSeconds, String payload) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("Signing secret must not be blank");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String signedInput = epochSeconds + "." + (payload == null ? "" : payload);
            byte[] digest = mac.doFinal(signedInput.getBytes(StandardCharsets.UTF_8));
            return "sha256=" + HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to initialize HMAC-SHA256", ex);
        }
    }
}
