package com.incidentiq.security.config;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Configures RS256 {@link NimbusJwtEncoder} and {@link NimbusJwtDecoder} from externally
 * provided RSA key locations. Fails fast if required keys are missing unless
 * {@code ephemeral-test-keys=true} is explicitly enabled in a test profile.
 */
@Configuration
@EnableConfigurationProperties(SecurityProperties.class)
public class JwtConfig {

    @Bean
    public KeyPair jwtRsaKeyPair(SecurityProperties properties) {
        SecurityProperties.Jwt jwt = properties.getJwt();
        if (jwt.getPrivateKeyLocation() != null && jwt.getPublicKeyLocation() != null) {
            RSAPublicKey publicKey = readPublicKey(jwt.getPublicKeyLocation());
            RSAPrivateKey privateKey = readPrivateKey(jwt.getPrivateKeyLocation());
            return new KeyPair(publicKey, privateKey);
        }
        if (jwt.isEphemeralTestKeys()) {
            return generateTestKeyPair();
        }
        throw new IllegalStateException(
                "Missing JWT RSA key configuration: set incidentiq.security.jwt.private-key-location "
                        + "and incidentiq.security.jwt.public-key-location (JWT_PRIVATE_KEY_LOCATION / JWT_PUBLIC_KEY_LOCATION)."
        );
    }

    @Bean
    public JwtEncoder jwtEncoder(KeyPair jwtRsaKeyPair) {
        RSAPublicKey publicKey = (RSAPublicKey) jwtRsaKeyPair.getPublic();
        RSAPrivateKey privateKey = (RSAPrivateKey) jwtRsaKeyPair.getPrivate();
        RSAKey jwk = new RSAKey.Builder(publicKey)
                .privateKey(privateKey)
                .build();
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(jwk)));
    }

    @Bean
    public JwtDecoder jwtDecoder(KeyPair jwtRsaKeyPair, SecurityProperties properties) {
        RSAPublicKey publicKey = (RSAPublicKey) jwtRsaKeyPair.getPublic();
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(publicKey)
                .signatureAlgorithm(SignatureAlgorithm.RS256)
                .build();

        OAuth2TokenValidator<Jwt> validator = new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(),
                new JwtIssuerValidator(properties.getJwt().getIssuer()),
                new AudienceValidator(properties.getJwt().getAudience())
        );
        decoder.setJwtValidator(validator);
        return decoder;
    }

    private RSAPublicKey readPublicKey(Resource resource) {
        if (!resource.exists()) {
            throw new IllegalStateException("JWT public key resource does not exist: " + resource);
        }
        try {
            String pem = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8)
                    .replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s", "");
            byte[] decoded = Base64.getDecoder().decode(pem);
            return (RSAPublicKey) KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(decoded));
        } catch (IOException | NoSuchAlgorithmException | InvalidKeySpecException | IllegalArgumentException ex) {
            throw new IllegalStateException("Failed to load RSA public key from " + resource, ex);
        }
    }

    private RSAPrivateKey readPrivateKey(Resource resource) {
        if (!resource.exists()) {
            throw new IllegalStateException("JWT private key resource does not exist: " + resource);
        }
        try {
            String pem = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8)
                    .replace("-----BEGIN PRIVATE KEY-----", "")
                    .replace("-----END PRIVATE KEY-----", "")
                    .replaceAll("\\s", "");
            byte[] decoded = Base64.getDecoder().decode(pem);
            return (RSAPrivateKey) KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(decoded));
        } catch (IOException | NoSuchAlgorithmException | InvalidKeySpecException | IllegalArgumentException ex) {
            throw new IllegalStateException("Failed to load RSA private key from " + resource, ex);
        }
    }

    private KeyPair generateTestKeyPair() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("RSA KeyPairGenerator unavailable", ex);
        }
    }

    static final class AudienceValidator implements OAuth2TokenValidator<Jwt> {

        private static final OAuth2Error INVALID_AUDIENCE =
                new OAuth2Error("invalid_token", "The required audience claim is missing or invalid", null);

        private final String expectedAudience;

        AudienceValidator(String expectedAudience) {
            this.expectedAudience = expectedAudience;
        }

        @Override
        public OAuth2TokenValidatorResult validate(Jwt jwt) {
            List<String> audiences = jwt.getAudience();
            if (audiences != null && audiences.contains(expectedAudience)) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(INVALID_AUDIENCE);
        }
    }
}
