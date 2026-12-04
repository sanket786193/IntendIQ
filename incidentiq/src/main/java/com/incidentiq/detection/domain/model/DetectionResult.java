package com.incidentiq.detection.domain.model;

import com.incidentiq.detection.domain.model.DetectionWindow.EvidenceSnapshot;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record DetectionResult(
        UUID ruleId,
        int ruleRevision,
        RuleType ruleType,
        boolean triggered,
        double observedValue,
        double configuredThreshold,
        int totalSampleCount,
        int matchingEventCount,
        Instant windowStart,
        Instant windowEnd,
        Instant evaluationTimestamp,
        IncidentSeverity severity,
        List<EvidenceSnapshot> evidenceReferences,
        String reason
) {
    public static DetectionResult notTriggered(
            DetectionRule rule,
            DetectionWindow window,
            double observedValue,
            double configuredThreshold,
            int matchingEventCount,
            Instant evalTime,
            String reason
    ) {
        return new DetectionResult(
                rule.id(),
                rule.revision(),
                rule.ruleType(),
                false,
                observedValue,
                configuredThreshold,
                window.totalSamples(),
                matchingEventCount,
                window.windowStart(),
                window.windowEnd(),
                evalTime,
                rule.severity(),
                List.of(),
                reason
        );
    }
}
