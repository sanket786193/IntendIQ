package com.incidentiq.ingestion.infrastructure.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@Validated
@ConfigurationProperties(prefix = "incidentiq.ingestion")
public class IngestionProperties {

    private boolean enabled = true;

    @Min(1)
    private int maxBatchSize = 500;

    @Min(1024)
    private int maxPayloadBytes = 2_097_152; // 2 MiB

    @Min(64)
    private int maxMessageLength = 8192;

    @Min(256)
    private int maxStackTraceLength = 32768;

    @Min(256)
    private int maxAttributesBytes = 16384;

    @Min(1)
    private int maxAttributeCount = 50;

    @Min(1)
    private int maxAttributeDepth = 5;

    @NotNull
    private Duration maxFutureSkew = Duration.ofMinutes(5);

    @NotNull
    private Duration maxPastAge = Duration.ofDays(90);

    @NotNull
    private Duration maxKeywordSearchRange = Duration.ofDays(7);

    private List<String> extraSensitiveKeys = new ArrayList<>();

    @Valid
    private final RateLimit rateLimit = new RateLimit();

    @Valid
    private final Persistence persistence = new Persistence();

    @Valid
    private final Retention retention = new Retention();

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getMaxBatchSize() {
        return maxBatchSize;
    }

    public void setMaxBatchSize(int maxBatchSize) {
        this.maxBatchSize = maxBatchSize;
    }

    public int getMaxPayloadBytes() {
        return maxPayloadBytes;
    }

    public void setMaxPayloadBytes(int maxPayloadBytes) {
        this.maxPayloadBytes = maxPayloadBytes;
    }

    public int getMaxMessageLength() {
        return maxMessageLength;
    }

    public void setMaxMessageLength(int maxMessageLength) {
        this.maxMessageLength = maxMessageLength;
    }

    public int getMaxStackTraceLength() {
        return maxStackTraceLength;
    }

    public void setMaxStackTraceLength(int maxStackTraceLength) {
        this.maxStackTraceLength = maxStackTraceLength;
    }

    public int getMaxAttributesBytes() {
        return maxAttributesBytes;
    }

    public void setMaxAttributesBytes(int maxAttributesBytes) {
        this.maxAttributesBytes = maxAttributesBytes;
    }

    public int getMaxAttributeCount() {
        return maxAttributeCount;
    }

    public void setMaxAttributeCount(int maxAttributeCount) {
        this.maxAttributeCount = maxAttributeCount;
    }

    public int getMaxAttributeDepth() {
        return maxAttributeDepth;
    }

    public void setMaxAttributeDepth(int maxAttributeDepth) {
        this.maxAttributeDepth = maxAttributeDepth;
    }

    public Duration getMaxFutureSkew() {
        return maxFutureSkew;
    }

    public void setMaxFutureSkew(Duration maxFutureSkew) {
        this.maxFutureSkew = maxFutureSkew;
    }

    public Duration getMaxPastAge() {
        return maxPastAge;
    }

    public void setMaxPastAge(Duration maxPastAge) {
        this.maxPastAge = maxPastAge;
    }

    public Duration getMaxKeywordSearchRange() {
        return maxKeywordSearchRange;
    }

    public void setMaxKeywordSearchRange(Duration maxKeywordSearchRange) {
        this.maxKeywordSearchRange = maxKeywordSearchRange;
    }

    public List<String> getExtraSensitiveKeys() {
        return extraSensitiveKeys;
    }

    public void setExtraSensitiveKeys(List<String> extraSensitiveKeys) {
        this.extraSensitiveKeys = extraSensitiveKeys;
    }

    public RateLimit getRateLimit() {
        return rateLimit;
    }

    public Persistence getPersistence() {
        return persistence;
    }

    public Retention getRetention() {
        return retention;
    }

    public static class RateLimit {
        private boolean enabled = true;

        @Min(1)
        private int requestsPerMinute = 60;

        @Min(1)
        private int eventsPerMinute = 10_000;

        @Min(1)
        private int maxConcurrentRequests = 32;

        @Min(1)
        private int invalidCredentialPerIpPerMinute = 20;

        @Min(100)
        private int maxEntries = 10_000;

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public int getRequestsPerMinute() {
            return requestsPerMinute;
        }

        public void setRequestsPerMinute(int requestsPerMinute) {
            this.requestsPerMinute = requestsPerMinute;
        }

        public int getEventsPerMinute() {
            return eventsPerMinute;
        }

        public void setEventsPerMinute(int eventsPerMinute) {
            this.eventsPerMinute = eventsPerMinute;
        }

        public int getMaxConcurrentRequests() {
            return maxConcurrentRequests;
        }

        public void setMaxConcurrentRequests(int maxConcurrentRequests) {
            this.maxConcurrentRequests = maxConcurrentRequests;
        }

        public int getInvalidCredentialPerIpPerMinute() {
            return invalidCredentialPerIpPerMinute;
        }

        public void setInvalidCredentialPerIpPerMinute(int invalidCredentialPerIpPerMinute) {
            this.invalidCredentialPerIpPerMinute = invalidCredentialPerIpPerMinute;
        }

        public int getMaxEntries() {
            return maxEntries;
        }

        public void setMaxEntries(int maxEntries) {
            this.maxEntries = maxEntries;
        }
    }

    public static class Persistence {
        @Min(1)
        private int batchSize = 200;

        public int getBatchSize() {
            return batchSize;
        }

        public void setBatchSize(int batchSize) {
            this.batchSize = batchSize;
        }
    }

    public static class Retention {
        private boolean enabled = true;

        @NotNull
        private Duration duration = Duration.ofDays(30);

        @Min(10)
        private int deleteBatchSize = 1000;

        @NotNull
        private Duration fixedDelay = Duration.ofHours(1);

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public Duration getDuration() {
            return duration;
        }

        public void setDuration(Duration duration) {
            this.duration = duration;
        }

        public int getDeleteBatchSize() {
            return deleteBatchSize;
        }

        public void setDeleteBatchSize(int deleteBatchSize) {
            this.deleteBatchSize = deleteBatchSize;
        }

        public Duration getFixedDelay() {
            return fixedDelay;
        }

        public void setFixedDelay(Duration fixedDelay) {
            this.fixedDelay = fixedDelay;
        }
    }
}
