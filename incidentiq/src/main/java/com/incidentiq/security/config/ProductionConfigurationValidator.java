package com.incidentiq.security.config;

import java.util.List;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Fails fast on startup in the {@code prod} profile if required secrets,
 * RSA JWT key locations, CORS allowlists, or safe production defaults are missing
 * or accidentally left at development values.
 */
@Component
@Profile("prod")
public class ProductionConfigurationValidator implements InitializingBean {

    private static final String DEV_REDIS_DEFAULT = "incidentiq-dev-redis";

    private final Environment environment;
    private final SecurityProperties securityProperties;

    public ProductionConfigurationValidator(Environment environment, SecurityProperties securityProperties) {
        this.environment = environment;
        this.securityProperties = securityProperties;
    }

    @Override
    public void afterPropertiesSet() {
        requireNonBlank("spring.datasource.url", "DB_URL");
        requireNonBlank("spring.datasource.username", "DB_USERNAME");
        requireNonBlank("spring.datasource.password", "DB_PASSWORD");

        String ddlAuto = environment.getProperty("spring.jpa.hibernate.ddl-auto", "validate");
        if (!"validate".equalsIgnoreCase(ddlAuto) && !"none".equalsIgnoreCase(ddlAuto)) {
            throw new IllegalStateException("Production profile requires spring.jpa.hibernate.ddl-auto=validate");
        }

        SecurityProperties.Jwt jwt = securityProperties.getJwt();
        if (jwt.isEphemeralTestKeys()) {
            throw new IllegalStateException("Production profile forbids incidentiq.security.jwt.ephemeral-test-keys=true");
        }
        if (jwt.getPrivateKeyLocation() == null || jwt.getPublicKeyLocation() == null) {
            throw new IllegalStateException("Production profile requires JWT_PRIVATE_KEY_LOCATION and JWT_PUBLIC_KEY_LOCATION");
        }

        String hmacSecret = environment.getProperty("incidentiq.security.credential.hmac-secret", "");
        if (hmacSecret.isBlank() || hmacSecret.trim().length() < 32) {
            throw new IllegalStateException(
                    "Production profile requires SERVICE_CREDENTIAL_HMAC_SECRET (min 32 characters)"
            );
        }

        boolean redisEnabled = Boolean.parseBoolean(environment.getProperty("incidentiq.reliability.redis-enabled", "true"));
        if (redisEnabled) {
            String redisPassword = environment.getProperty("spring.data.redis.password", "");
            if (redisPassword.isBlank() || DEV_REDIS_DEFAULT.equals(redisPassword.trim())) {
                throw new IllegalStateException(
                        "Production profile with Redis enabled requires a non-default REDIS_PASSWORD"
                );
            }
        }

        boolean allowPrivateWebhooks = Boolean.parseBoolean(
                environment.getProperty("incidentiq.notification.webhook.allow-private-targets", "false")
        );
        if (allowPrivateWebhooks) {
            throw new IllegalStateException(
                    "Production profile forbids incidentiq.notification.webhook.allow-private-targets=true"
            );
        }

        List<String> origins = securityProperties.getCors().getAllowedOrigins();
        if (origins == null || origins.isEmpty() || origins.stream().anyMatch(o -> o == null || o.isBlank() || "*".equals(o.trim()))) {
            throw new IllegalStateException(
                    "Production profile requires explicit non-wildcard CORS_ALLOWED_ORIGIN configuration"
            );
        }
    }

    private void requireNonBlank(String propertyKey, String envHint) {
        String value = environment.getProperty(propertyKey, "");
        if (value.isBlank()) {
            throw new IllegalStateException(
                    "Missing mandatory production configuration " + propertyKey + " (set " + envHint + ")"
            );
        }
    }
}
