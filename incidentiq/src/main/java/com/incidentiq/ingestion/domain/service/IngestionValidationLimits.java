package com.incidentiq.ingestion.domain.service;

import java.time.Duration;

public record IngestionValidationLimits(
        int maxMessageLength,
        int maxStackTraceLength,
        int maxAttributesBytes,
        int maxAttributeCount,
        int maxAttributeDepth,
        Duration maxFutureSkew,
        Duration maxPastAge
) {
    public static IngestionValidationLimits defaults() {
        return new IngestionValidationLimits(
                8192,
                32768,
                16384,
                50,
                5,
                Duration.ofMinutes(5),
                Duration.ofDays(90)
        );
    }
}
