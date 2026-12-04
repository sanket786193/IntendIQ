package com.incidentiq.detection.domain.strategy;

import com.incidentiq.detection.domain.algorithm.SeverityClassifier;
import com.incidentiq.detection.domain.model.DetectionResult;
import com.incidentiq.detection.domain.model.DetectionRule;
import com.incidentiq.detection.domain.model.DetectionWindow;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import com.incidentiq.detection.domain.model.RuleType;
import java.time.Instant;
import java.util.Locale;

public class ErrorRateStrategy implements DetectionStrategy {

    private final SeverityClassifier severityClassifier;

    public ErrorRateStrategy(SeverityClassifier severityClassifier) {
        this.severityClassifier = severityClassifier;
    }

    @Override
    public RuleType supportedType() {
        return RuleType.ERROR_RATE;
    }

    @Override
    public DetectionResult evaluate(DetectionRule rule, DetectionWindow window, Instant evaluationTimestamp) {
        double thresholdPct = rule.thresholdConfig().percentageThreshold() != null
                ? rule.thresholdConfig().percentageThreshold()
                : 10.0;
        int totalSamples = window.totalSamples();
        int failedCount = window.matchingCount();

        if (totalSamples == 0) {
            return DetectionResult.notTriggered(
                    rule, window, 0.0, thresholdPct, failedCount, evaluationTimestamp,
                    "No completed request samples available in window"
            );
        }

        double errorRatePct = (failedCount * 100.0) / totalSamples;
        if (totalSamples < rule.minimumSamples()) {
            return DetectionResult.notTriggered(
                    rule, window, errorRatePct, thresholdPct, failedCount, evaluationTimestamp,
                    "Sample count " + totalSamples + " below minimumSamples " + rule.minimumSamples()
            );
        }

        boolean triggered = errorRatePct >= thresholdPct;
        if (!triggered) {
            return DetectionResult.notTriggered(
                    rule, window, errorRatePct, thresholdPct, failedCount, evaluationTimestamp,
                    String.format(Locale.ROOT, "HTTP error rate %.2f%% below threshold %.2f%% (%d/%d)",
                            errorRatePct, thresholdPct, failedCount, totalSamples)
            );
        }

        IncidentSeverity severity = severityClassifier.classify(rule, errorRatePct, thresholdPct);
        String reason = String.format(
                Locale.ROOT,
                "HTTP error rate reached %.2f%% (%d failed / %d requests) in %d-second window (threshold: %.2f%%)",
                errorRatePct, failedCount, totalSamples, rule.windowSeconds(), thresholdPct
        );
        return new DetectionResult(
                rule.id(), rule.revision(), RuleType.ERROR_RATE, true, errorRatePct, thresholdPct,
                totalSamples, failedCount, window.windowStart(), window.windowEnd(),
                evaluationTimestamp, severity, window.evidenceSnapshots(), reason
        );
    }
}
