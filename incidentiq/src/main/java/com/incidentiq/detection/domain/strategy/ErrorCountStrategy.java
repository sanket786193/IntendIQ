package com.incidentiq.detection.domain.strategy;

import com.incidentiq.detection.domain.algorithm.SeverityClassifier;
import com.incidentiq.detection.domain.model.DetectionResult;
import com.incidentiq.detection.domain.model.DetectionRule;
import com.incidentiq.detection.domain.model.DetectionWindow;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import com.incidentiq.detection.domain.model.RuleType;
import java.time.Instant;

public class ErrorCountStrategy implements DetectionStrategy {

    private final SeverityClassifier severityClassifier;

    public ErrorCountStrategy(SeverityClassifier severityClassifier) {
        this.severityClassifier = severityClassifier;
    }

    @Override
    public RuleType supportedType() {
        return RuleType.ERROR_COUNT;
    }

    @Override
    public DetectionResult evaluate(DetectionRule rule, DetectionWindow window, Instant evaluationTimestamp) {
        int threshold = rule.thresholdConfig().countThreshold() != null
                ? rule.thresholdConfig().countThreshold()
                : 1;
        int matching = window.matchingCount();
        boolean triggered = matching >= threshold;

        if (!triggered) {
            return DetectionResult.notTriggered(
                    rule, window, matching, threshold, matching, evaluationTimestamp,
                    matching + " matching events observed below threshold of " + threshold + " in " + rule.windowSeconds() + "s window"
            );
        }

        IncidentSeverity severity = severityClassifier.classify(rule, matching, threshold);
        String reason = matching + " matching error events occurred within a " + rule.windowSeconds() + "-second window (threshold: " + threshold + ")";
        return new DetectionResult(
                rule.id(), rule.revision(), RuleType.ERROR_COUNT, true, matching, threshold,
                window.totalSamples(), matching, window.windowStart(), window.windowEnd(),
                evaluationTimestamp, severity, window.evidenceSnapshots(), reason
        );
    }
}
