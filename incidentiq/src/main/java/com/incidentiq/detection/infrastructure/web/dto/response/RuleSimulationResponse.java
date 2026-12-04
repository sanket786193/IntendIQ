package com.incidentiq.detection.infrastructure.web.dto.response;

import com.incidentiq.detection.application.result.RuleSimulationResult;
import com.incidentiq.detection.application.result.RuleSimulationResult.SimulatedDetectionSample;
import java.util.List;
import java.util.UUID;

public record RuleSimulationResponse(
        UUID ruleId,
        int ruleRevision,
        int eventsEvaluated,
        boolean truncated,
        int thresholdViolations,
        List<SimulatedDetectionSample> sampleDetections
) {
    public static RuleSimulationResponse from(RuleSimulationResult r) {
        return new RuleSimulationResponse(
                r.ruleId(), r.ruleRevision(), r.eventsEvaluated(), r.truncated(),
                r.thresholdViolations(), r.sampleDetections()
        );
    }
}
