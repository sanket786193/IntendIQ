package com.incidentiq.detection.application.result;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record RuleSimulationResult(
        UUID ruleId,
        int ruleRevision,
        int eventsEvaluated,
        boolean truncated,
        int thresholdViolations,
        List<SimulatedDetectionSample> sampleDetections
) {
    public record SimulatedDetectionSample(
            Instant windowEnd,
            double observedValue,
            double threshold,
            String severity,
            String reason
    ) {
    }
}
