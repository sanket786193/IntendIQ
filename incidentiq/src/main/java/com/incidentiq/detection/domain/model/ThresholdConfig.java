package com.incidentiq.detection.domain.model;

public record ThresholdConfig(
        Integer countThreshold,
        Double percentageThreshold,
        Long latencyThresholdMs,
        Integer minimumViolations,
        Integer escalationMultiplier
) {
    public static ThresholdConfig forErrorCount(int count) {
        return new ThresholdConfig(count, null, null, null, null);
    }

    public static ThresholdConfig forErrorRate(double percentage) {
        return new ThresholdConfig(null, percentage, null, null, null);
    }

    public static ThresholdConfig forLatency(long latencyThresholdMs, int minimumViolations) {
        return new ThresholdConfig(null, null, latencyThresholdMs, minimumViolations, null);
    }

    public static ThresholdConfig forCriticalEvent() {
        return new ThresholdConfig(1, null, null, null, null);
    }
}
