package com.incidentiq.service.infrastructure.credential;

import com.incidentiq.service.application.port.out.ServiceCredentialCryptoPort;
import com.incidentiq.service.domain.model.ServiceEnvironment;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

/**
 * Cryptographic generator and constant-time verifier for service API keys.
 *
 * <p>Format: {@code iiq_<env>_<keyId>.<secret>} where {@code keyId} is a 12-char public
 * identifier for O(1) indexed lookup and {@code secret} is 32 bytes (256 bits) of
 * {@link SecureRandom} entropy encoded as URL-safe Base64.
 */
@Component
public class SecureServiceCredentialCryptoAdapter implements ServiceCredentialCryptoPort {

    private static final String KEY_ID_ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789";
    private static final int KEY_ID_LENGTH = 12;
    private static final int SECRET_BYTE_LENGTH = 32;
    private static final Pattern API_KEY_PATTERN =
            Pattern.compile("^(iiq_(?:dev|stg|prod)_[a-z0-9]{12})\\.([A-Za-z0-9_-]{40,128})$");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final ServiceCredentialProperties credentialProperties;

    public SecureServiceCredentialCryptoAdapter(ServiceCredentialProperties credentialProperties) {
        this(credentialProperties, null);
    }

    @Autowired
    public SecureServiceCredentialCryptoAdapter(
            ServiceCredentialProperties credentialProperties,
            Environment environment
    ) {
        this.credentialProperties = credentialProperties;
        if (environment != null && environment.acceptsProfiles(Profiles.of("prod"))) {
            String hmacSecret = credentialProperties.getHmacSecret();
            if (hmacSecret == null || hmacSecret.isBlank() || hmacSecret.trim().length() < 32) {
                throw new IllegalStateException(
                        "Production profile requires SERVICE_CREDENTIAL_HMAC_SECRET (incidentiq.security.credential.hmac-secret) "
                                + "to be at least 32 characters"
                );
            }
        }
    }

    @Override
    public GeneratedKeyMaterial generate(ServiceEnvironment environment) {
        String randomId = randomAlphaNumeric(KEY_ID_LENGTH);
        String keyIdentifier = "iiq_" + environment.shortCode() + "_" + randomId;
        String displayPrefix = "iiq_" + environment.shortCode() + "_" + randomId.substring(0, 4) + "****";

        byte[] secretBytes = new byte[SECRET_BYTE_LENGTH];
        SECURE_RANDOM.nextBytes(secretBytes);
        String rawSecret = Base64.getUrlEncoder().withoutPadding().encodeToString(secretBytes);
        String fullApiKey = keyIdentifier + "." + rawSecret;
        String secretHash = hashSecret(rawSecret);

        return new GeneratedKeyMaterial(keyIdentifier, displayPrefix, fullApiKey, secretHash);
    }

    @Override
    public Optional<ParsedApiKey> parseApiKey(String rawApiKey) {
        if (rawApiKey == null || rawApiKey.isBlank()) {
            return Optional.empty();
        }
        Matcher matcher = API_KEY_PATTERN.matcher(rawApiKey.trim());
        if (!matcher.matches()) {
            return Optional.empty();
        }
        return Optional.of(new ParsedApiKey(matcher.group(1), matcher.group(2)));
    }

    @Override
    public boolean matchesSecret(String rawSecret, String expectedSecretHash) {
        if (rawSecret == null || expectedSecretHash == null) {
            return false;
        }
        String candidateHash = hashSecret(rawSecret);
        return MessageDigest.isEqual(
                candidateHash.getBytes(StandardCharsets.UTF_8),
                expectedSecretHash.getBytes(StandardCharsets.UTF_8)
        );
    }

    public String hashSecret(String rawSecret) {
        String hmacSecret = credentialProperties.getHmacSecret();
        if (hmacSecret != null && !hmacSecret.isBlank()) {
            try {
                Mac mac = Mac.getInstance("HmacSHA256");
                mac.init(new SecretKeySpec(hmacSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
                return HexFormat.of().formatHex(mac.doFinal(rawSecret.getBytes(StandardCharsets.UTF_8)));
            } catch (NoSuchAlgorithmException | InvalidKeyException ex) {
                throw new IllegalStateException("Failed to compute HMAC-SHA-256 credential hash", ex);
            }
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(rawSecret.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    private String randomAlphaNumeric(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(KEY_ID_ALPHABET.charAt(SECURE_RANDOM.nextInt(KEY_ID_ALPHABET.length())));
        }
        return sb.toString();
    }
}
