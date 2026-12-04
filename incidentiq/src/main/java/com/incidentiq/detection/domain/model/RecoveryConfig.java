package com.incidentiq.detection.domain.model;

import com.incidentiq.detection.domain.exception.InvalidDetectionRuleException;

/**
 * Hysteresis configuration governing automatic episode recovery transitions.
 * Never treats complete ingestion silence (zero observed samples) as healthy recovery.
 */
public record RecoveryConfig(
        double recoveryThreshold,
        int recoveryDurationSeconds,
        int minimumRecoverySamples
) {
    public RecoveryConfig {
        if (Double.isNaN(recoveryThreshold) || Double.isInfinite(recoveryThreshold) || recoveryThreshold < 0) {
            throw new InvalidDetectionRuleException("recoveryThreshold must be non-negative and finite");
        }
        if (recoveryDurationSeconds < 0) {
            throw new InvalidDetectionRuleException("recoveryDurationSeconds must be >= 0");
        }
        if (minimumRecoverySamples < 1) {
            throw new InvalidDetectionRuleException("minimumRecoverySamples must be >= 1");
        }
    }

    public static RecoveryConfig defaultFor(RuleType type, ThresholdConfig threshold) {
        return switch (type) {
            case ERROR_COUNT -> {
                int t = threshold.countThreshold() != null ? threshold.countThreshold() : 5;
                yield new RecoveryConfig(Math.max(0, t / 2), 60, 1);
            }
            case ERROR_RATE -> {
                double p = threshold.percentageThreshold() != null ? threshold.percentageThreshold() : 10.0;
                yield new RecoveryConfig(Math.max(0.0, p * 0.5), 120, 10);
            }
            case LATENCY_THRESHOLD -> {
                int v = threshold.minimumViolations() != null ? threshold.minimumViolations() : 10;
                yield new RecoveryConfig(Math.max(0, v / 2), 120, 10);
            }
            case CRITICAL_EVENT -> new RecoveryConfig(0.0, 300, 1);
        };
    }
}
