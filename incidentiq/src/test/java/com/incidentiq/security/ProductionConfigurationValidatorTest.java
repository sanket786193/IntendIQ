package com.incidentiq.security;

import com.incidentiq.notification.infrastructure.security.AesSecretCipherAdapter;
import com.incidentiq.security.config.ProductionConfigurationValidator;
import com.incidentiq.security.config.SecurityProperties;
import com.incidentiq.service.infrastructure.credential.SecureServiceCredentialCryptoAdapter;
import com.incidentiq.service.infrastructure.credential.ServiceCredentialProperties;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionConfigurationValidatorTest {

    @Test
    void rejectsMissingOrInsecureProductionSecretsAndAllowsValidProdConfig() {
        MockEnvironment validEnv = new MockEnvironment()
                .withProperty("spring.datasource.url", "jdbc:postgresql://postgres:5432/incidentiq")
                .withProperty("spring.datasource.username", "incidentiq")
                .withProperty("spring.datasource.password", "strong-prod-db-pass-9876")
                .withProperty("spring.jpa.hibernate.ddl-auto", "validate")
                .withProperty("incidentiq.security.credential.hmac-secret", "prod-hmac-secret-at-least-32-chars-long!")
                .withProperty("incidentiq.reliability.redis-enabled", "true")
                .withProperty("spring.data.redis.password", "strong-prod-redis-pass-12345")
                .withProperty("incidentiq.notification.webhook.allow-private-targets", "false");
        validEnv.setActiveProfiles("prod");

        SecurityProperties props = validSecurityProperties();
        ProductionConfigurationValidator validator = new ProductionConfigurationValidator(validEnv, props);
        assertThatCode(validator::afterPropertiesSet).doesNotThrowAnyException();

        // Dev Redis password rejected in prod
        MockEnvironment devRedisEnv = new MockEnvironment()
                .withProperty("spring.datasource.url", "jdbc:postgresql://postgres:5432/incidentiq")
                .withProperty("spring.datasource.username", "incidentiq")
                .withProperty("spring.datasource.password", "strong-prod-db-pass-9876")
                .withProperty("incidentiq.security.credential.hmac-secret", "prod-hmac-secret-at-least-32-chars-long!")
                .withProperty("incidentiq.reliability.redis-enabled", "true")
                .withProperty("spring.data.redis.password", "incidentiq-dev-redis");
        devRedisEnv.setActiveProfiles("prod");
        assertThatThrownBy(() -> new ProductionConfigurationValidator(devRedisEnv, props).afterPropertiesSet())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("REDIS_PASSWORD");

        // Wildcard CORS rejected in prod
        SecurityProperties wildcardCors = validSecurityProperties();
        wildcardCors.getCors().setAllowedOrigins(List.of("*"));
        assertThatThrownBy(() -> new ProductionConfigurationValidator(validEnv, wildcardCors).afterPropertiesSet())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CORS_ALLOWED_ORIGIN");

        // AesSecretCipherAdapter and SecureServiceCredentialCryptoAdapter refuse blank secret in prod
        assertThatThrownBy(() -> new AesSecretCipherAdapter("", validEnv))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SERVICE_CREDENTIAL_HMAC_SECRET");

        ServiceCredentialProperties credProps = new ServiceCredentialProperties();
        credProps.setHmacSecret("short");
        assertThatThrownBy(() -> new SecureServiceCredentialCryptoAdapter(credProps, validEnv))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SERVICE_CREDENTIAL_HMAC_SECRET");
    }

    private static SecurityProperties validSecurityProperties() {
        SecurityProperties props = new SecurityProperties();
        props.getJwt().setEphemeralTestKeys(false);
        props.getJwt().setPrivateKeyLocation(new ByteArrayResource(new byte[]{1}));
        props.getJwt().setPublicKeyLocation(new ByteArrayResource(new byte[]{1}));
        props.getCors().setAllowedOrigins(List.of("https://incidentiq.example.com"));
        return props;
    }
}
