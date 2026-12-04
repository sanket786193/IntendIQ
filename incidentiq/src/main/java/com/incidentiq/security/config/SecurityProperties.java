package com.incidentiq.security.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;
import org.springframework.validation.annotation.Validated;

/**
 * Strongly typed security configuration properties for JWT, password hashing,
 * authentication rate limiting, and CORS allowlisting.
 */
@Validated
@ConfigurationProperties(prefix = "incidentiq.security")
public class SecurityProperties {

    @Valid
    private final Jwt jwt = new Jwt();

    @Valid
    private final Password password = new Password();

    @Valid
    private final RateLimit rateLimit = new RateLimit();

    @Valid
    private final Cors cors = new Cors();

    public Jwt getJwt() {
        return jwt;
    }

    public Password getPassword() {
        return password;
    }

    public RateLimit getRateLimit() {
        return rateLimit;
    }

    public Cors getCors() {
        return cors;
    }

    public static class Jwt {
        @NotBlank
        private String issuer = "incidentiq";

        @NotBlank
        private String audience = "incidentiq-api";

        @NotNull
        private Duration accessTokenExpiration = Duration.ofMinutes(15);

        @NotNull
        private Duration refreshTokenExpiration = Duration.ofDays(7);

        private Resource privateKeyLocation;

        private Resource publicKeyLocation;

        /**
         * Explicit opt-in ONLY for automated test profiles when static test key fixtures
         * are not supplied. Must remain false in dev and prod profiles.
         */
        private boolean ephemeralTestKeys = false;

        public String getIssuer() {
            return issuer;
        }

        public void setIssuer(String issuer) {
            this.issuer = issuer;
        }

        public String getAudience() {
            return audience;
        }

        public void setAudience(String audience) {
            this.audience = audience;
        }

        public Duration getAccessTokenExpiration() {
            return accessTokenExpiration;
        }

        public void setAccessTokenExpiration(Duration accessTokenExpiration) {
            this.accessTokenExpiration = accessTokenExpiration;
        }

        public Duration getRefreshTokenExpiration() {
            return refreshTokenExpiration;
        }

        public void setRefreshTokenExpiration(Duration refreshTokenExpiration) {
            this.refreshTokenExpiration = refreshTokenExpiration;
        }

        public Resource getPrivateKeyLocation() {
            return privateKeyLocation;
        }

        public void setPrivateKeyLocation(Resource privateKeyLocation) {
            this.privateKeyLocation = privateKeyLocation;
        }

        public Resource getPublicKeyLocation() {
            return publicKeyLocation;
        }

        public void setPublicKeyLocation(Resource publicKeyLocation) {
            this.publicKeyLocation = publicKeyLocation;
        }

        public boolean isEphemeralTestKeys() {
            return ephemeralTestKeys;
        }

        public void setEphemeralTestKeys(boolean ephemeralTestKeys) {
            this.ephemeralTestKeys = ephemeralTestKeys;
        }
    }

    public static class Password {
        @Min(16)
        private int saltLength = 16;

        @Min(32)
        private int hashLength = 32;

        @Min(1)
        private int parallelism = 1;

        @Min(4096)
        private int memoryKb = 16384;

        @Min(1)
        private int iterations = 2;

        public int getSaltLength() {
            return saltLength;
        }

        public void setSaltLength(int saltLength) {
            this.saltLength = saltLength;
        }

        public int getHashLength() {
            return hashLength;
        }

        public void setHashLength(int hashLength) {
            this.hashLength = hashLength;
        }

        public int getParallelism() {
            return parallelism;
        }

        public void setParallelism(int parallelism) {
            this.parallelism = parallelism;
        }

        public int getMemoryKb() {
            return memoryKb;
        }

        public void setMemoryKb(int memoryKb) {
            this.memoryKb = memoryKb;
        }

        public int getIterations() {
            return iterations;
        }

        public void setIterations(int iterations) {
            this.iterations = iterations;
        }
    }

    public static class RateLimit {
        private boolean enabled = true;

        @NotNull
        private Duration window = Duration.ofMinutes(15);

        @Min(100)
        private int maxEntries = 10_000;

        @Min(1)
        private int registerPerIpLimit = 5;

        @Min(1)
        private int loginPerIpLimit = 20;

        @Min(1)
        private int loginPerEmailLimit = 10;

        @Min(1)
        private int failedLoginLimit = 5;

        @Min(1)
        private int refreshPerIpLimit = 30;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public Duration getWindow() {
            return window;
        }

        public void setWindow(Duration window) {
            this.window = window;
        }

        public int getMaxEntries() {
            return maxEntries;
        }

        public void setMaxEntries(int maxEntries) {
            this.maxEntries = maxEntries;
        }

        public int getRegisterPerIpLimit() {
            return registerPerIpLimit;
        }

        public void setRegisterPerIpLimit(int registerPerIpLimit) {
            this.registerPerIpLimit = registerPerIpLimit;
        }

        public int getLoginPerIpLimit() {
            return loginPerIpLimit;
        }

        public void setLoginPerIpLimit(int loginPerIpLimit) {
            this.loginPerIpLimit = loginPerIpLimit;
        }

        public int getLoginPerEmailLimit() {
            return loginPerEmailLimit;
        }

        public void setLoginPerEmailLimit(int loginPerEmailLimit) {
            this.loginPerEmailLimit = loginPerEmailLimit;
        }

        public int getFailedLoginLimit() {
            return failedLoginLimit;
        }

        public void setFailedLoginLimit(int failedLoginLimit) {
            this.failedLoginLimit = failedLoginLimit;
        }

        public int getRefreshPerIpLimit() {
            return refreshPerIpLimit;
        }

        public void setRefreshPerIpLimit(int refreshPerIpLimit) {
            this.refreshPerIpLimit = refreshPerIpLimit;
        }
    }

    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>();

        public List<String> getAllowedOrigins() {
            return allowedOrigins;
        }

        public void setAllowedOrigins(List<String> allowedOrigins) {
            this.allowedOrigins = allowedOrigins;
        }
    }
}
