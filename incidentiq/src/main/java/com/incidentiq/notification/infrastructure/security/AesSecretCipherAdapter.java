package com.incidentiq.notification.infrastructure.security;

import com.incidentiq.notification.application.port.out.SecretCipherPort;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/**
 * Encrypts integration webhook URLs and HMAC signing secrets at rest using AES-256-GCM
 * with random 96-bit IVs so secrets never sit in plaintext in database columns or JSON exports.
 */
@Component
public class AesSecretCipherAdapter implements SecretCipherPort {

    private static final String PREFIX = "enc:v1:";
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;

    private final SecretKey key;
    private final SecureRandom random = new SecureRandom();

    public AesSecretCipherAdapter(String configuredSecret) {
        this(configuredSecret, false);
    }

    @Autowired
    public AesSecretCipherAdapter(
            @Value("${incidentiq.security.credential.hmac-secret:}") String configuredSecret,
            Environment environment
    ) {
        this(configuredSecret, environment != null && environment.acceptsProfiles(Profiles.of("prod")));
    }

    private AesSecretCipherAdapter(String configuredSecret, boolean productionProfile) {
        boolean hasSecret = configuredSecret != null && !configuredSecret.isBlank();
        if (productionProfile && (!hasSecret || configuredSecret.trim().length() < 32)) {
            throw new IllegalStateException(
                    "Production profile requires SERVICE_CREDENTIAL_HMAC_SECRET (incidentiq.security.credential.hmac-secret) "
                            + "to be at least 32 characters; refusing to use development cipher fallback"
            );
        }
        String material = hasSecret
                ? configuredSecret
                : "incidentiq-dev-notification-cipher-fallback";
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(("notif-v1|" + material).getBytes(StandardCharsets.UTF_8));
            this.key = new SecretKeySpec(digest, "AES");
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to initialize AES key", ex);
        }
    }

    @Override
    public String encrypt(String plaintext) {
        if (plaintext == null) {
            return null;
        }
        try {
            byte[] iv = new byte[IV_LENGTH];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] combined = ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array();
            return PREFIX + Base64.getEncoder().encodeToString(combined);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to encrypt integration secret", ex);
        }
    }

    @Override
    public String decrypt(String cipherText) {
        if (cipherText == null || cipherText.isBlank()) {
            return null;
        }
        if (!cipherText.startsWith(PREFIX)) {
            return cipherText;
        }
        try {
            byte[] combined = Base64.getDecoder().decode(cipherText.substring(PREFIX.length()));
            byte[] iv = new byte[IV_LENGTH];
            byte[] encrypted = new byte[combined.length - IV_LENGTH];
            ByteBuffer.wrap(combined).get(iv).get(encrypted);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new IllegalStateException("Failed to decrypt integration secret", ex);
        }
    }
}
