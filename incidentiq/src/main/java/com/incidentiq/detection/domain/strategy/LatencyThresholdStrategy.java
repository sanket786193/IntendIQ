package com.incidentiq.detection.domain.strategy;

import com.incidentiq.detection.domain.algorithm.SeverityClassifier;
import com.incidentiq.detection.domain.model.DetectionResult;
import com.incidentiq.detection.domain.model.DetectionRule;
import com.incidentiq.detection.domain.model.DetectionWindow;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import com.incidentiq.detection.domain.model.RuleType;
import java.time.Instant;

public class LatencyThresholdStrategy implements DetectionStrategy {

    private final SeverityClassifier severityClassifier;

    public LatencyThresholdStrategy(SeverityClassifier severityClassifier) {
        this.severityClassifier = severityClassifier;
    }

    @Override
    public RuleType supportedType() {
        return RuleType.LATENCY_THRESHOLD;
    }

    @Override
    public DetectionResult evaluate(DetectionRule rule, DetectionWindow window, Instant evaluationTimestamp) {
        long latencyLimitMs = rule.thresholdConfig().latencyThresholdMs() != null
                ? rule.thresholdConfig().latencyThresholdMs()
                : 2000L;
        int minViolations = rule.thresholdConfig().minimumViolations() != null
                ? rule.thresholdConfig().minimumViolations()
                : 10;

        int violations = window.latencyViolationCount();
        boolean triggered = violations >= minViolations;

        if (!triggered) {
            return DetectionResult.notTriggered(
                    rule, window, violations, minViolations, violations, evaluationTimestamp,
                    violations + " requests exceeded " + latencyLimitMs + "ms (minimum violations: " + minViolations + ")"
            );
        }

        IncidentSeverity severity = severityClassifier.classify(rule, violations, minViolations);
        String reason = violations + " completed requests exceeded " + latencyLimitMs + "ms within "
                + rule.windowSeconds() + "-second window (threshold: " + minViolations + " violations"
                + (window.maxObservedLatencyMs() != null ? ", max observed: " + window.maxObservedLatencyMs() + "ms)" : ")");
        return new DetectionResult(
                rule.id(), rule.revision(), RuleType.LATENCY_THRESHOLD, true, violations, minViolations,
                window.totalSamples(), violations, window.windowStart(), window.windowEnd(),
                evaluationTimestamp, severity, window.evidenceSnapshots(), reason
        );
    }
}
