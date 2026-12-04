package com.incidentiq.service.infrastructure.credential;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@Validated
@ConfigurationProperties(prefix = "incidentiq.security.credential")
public class ServiceCredentialProperties {

    @Min(1)
    private int maxActivePerService = 5;

    @Min(1)
    private int defaultExpirationDays = 90;

    @Min(1)
    private int maxExpirationDays = 365;

    /**
     * Optional HMAC-SHA-256 secret key for hashing service API credentials.
     * When blank, SHA-256 of the 256-bit CSPRNG secret is used.
     */
    private String hmacSecret = "";

    public int getMaxActivePerService() {
        return maxActivePerService;
    }

    public void setMaxActivePerService(int maxActivePerService) {
        this.maxActivePerService = maxActivePerService;
    }

    public int getDefaultExpirationDays() {
        return defaultExpirationDays;
    }

    public void setDefaultExpirationDays(int defaultExpirationDays) {
        this.defaultExpirationDays = defaultExpirationDays;
    }

    public int getMaxExpirationDays() {
        return maxExpirationDays;
    }

    public void setMaxExpirationDays(int maxExpirationDays) {
        this.maxExpirationDays = maxExpirationDays;
    }

    public String getHmacSecret() {
        return hmacSecret;
    }

    public void setHmacSecret(String hmacSecret) {
        this.hmacSecret = hmacSecret;
    }
}
