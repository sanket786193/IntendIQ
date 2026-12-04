package com.incidentiq.detection.domain.strategy;

import com.incidentiq.detection.domain.model.DetectionResult;
import com.incidentiq.detection.domain.model.DetectionRule;
import com.incidentiq.detection.domain.model.DetectionWindow;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import com.incidentiq.detection.domain.model.RuleType;
import java.time.Instant;

public class CriticalEventStrategy implements DetectionStrategy {

    @Override
    public RuleType supportedType() {
        return RuleType.CRITICAL_EVENT;
    }

    @Override
    public DetectionResult evaluate(DetectionRule rule, DetectionWindow window, Instant evaluationTimestamp) {
        int matching = window.matchingCount();
        boolean triggered = matching >= 1;
        if (!triggered) {
            return DetectionResult.notTriggered(
                    rule, window, matching, 1.0, matching, evaluationTimestamp,
                    "No critical event detected in window"
            );
        }

        IncidentSeverity severity = rule.severity();
        String reason = "Immediate critical failure event detected (" + matching + " event(s) in "
                + rule.windowSeconds() + "s window)";
        return new DetectionResult(
                rule.id(), rule.revision(), RuleType.CRITICAL_EVENT, true, matching, 1.0,
                window.totalSamples(), matching, window.windowStart(), window.windowEnd(),
                evaluationTimestamp, severity, window.evidenceSnapshots(), reason
        );
    }
}
