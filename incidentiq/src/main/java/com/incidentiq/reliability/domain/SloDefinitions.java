package com.incidentiq.reliability.domain;

/**
 * Pure domain backpressure & SLI error-budget calculations with hysteresis protection.
 */
public final class SloDefinitions {

    public enum BackpressureLevel {
        HEALTHY,
        ELEVATED,
        SHEDDING_NON_CRITICAL
    }

    private SloDefinitions() {
    }

    public static BackpressureLevel evaluateWithHysteresis(
            BackpressureLevel current,
            double utilizationPercent,
            double elevateThresholdPercent,
            double shedThresholdPercent,
            double recoverBelowPercent
    ) {
        if (utilizationPercent >= shedThresholdPercent) {
            return BackpressureLevel.SHEDDING_NON_CRITICAL;
        }
        if (current == BackpressureLevel.SHEDDING_NON_CRITICAL && utilizationPercent >= recoverBelowPercent) {
            return BackpressureLevel.SHEDDING_NON_CRITICAL;
        }
        if (utilizationPercent >= elevateThresholdPercent) {
            return BackpressureLevel.ELEVATED;
        }
        if (current == BackpressureLevel.ELEVATED && utilizationPercent >= recoverBelowPercent) {
            return BackpressureLevel.ELEVATED;
        }
        return BackpressureLevel.HEALTHY;
    }

    public static ErrorBudgetSnapshot calculateErrorBudget(
            String sloName,
            double targetSuccessPercent,
            long eligibleCount,
            long failedCount
    ) {
        if (targetSuccessPercent <= 0 || targetSuccessPercent > 100) {
            throw new IllegalArgumentException("targetSuccessPercent must be in (0, 100]");
        }
        double allowedFailureFraction = (100.0 - targetSuccessPercent) / 100.0;
        double allowedFailed = eligibleCount * allowedFailureFraction;
        double remainingBudget = allowedFailed - failedCount;
        double actualSuccessPercent = eligibleCount > 0
                ? ((eligibleCount - failedCount) * 100.0) / eligibleCount
                : 100.0;
        double burnRatio = allowedFailed > 0 ? failedCount / allowedFailed : (failedCount > 0 ? Double.POSITIVE_INFINITY : 0.0);
        return new ErrorBudgetSnapshot(
                sloName, targetSuccessPercent, eligibleCount, failedCount,
                actualSuccessPercent, allowedFailed, remainingBudget, burnRatio
        );
    }

    public record ErrorBudgetSnapshot(
            String sloName,
            double targetSuccessPercent,
            long eligibleRequests,
            long failedRequests,
            double actualSuccessPercent,
            double allowedFailedRequests,
            double remainingErrorBudgetRequests,
            double burnRatio
    ) {
    }
}
