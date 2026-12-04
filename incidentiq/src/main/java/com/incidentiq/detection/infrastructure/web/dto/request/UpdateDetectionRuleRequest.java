package com.incidentiq.detection.infrastructure.web.dto.request;

import com.incidentiq.detection.infrastructure.web.dto.request.CreateDetectionRuleRequest.ConditionsDto;
import com.incidentiq.detection.infrastructure.web.dto.request.CreateDetectionRuleRequest.RecoveryDto;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record UpdateDetectionRuleRequest(
        UUID serviceId,
        @Size(min = 1, max = 150) String name,
        @Size(max = 1000) String description,
        String environment,
        ConditionsDto conditions,
        String groupBy,
        @Min(1) Integer windowSeconds,
        Integer threshold,
        Double thresholdPercent,
        Long latencyThresholdMs,
        Integer minimumViolations,
        @Min(1) Integer minimumSamples,
        Integer escalationMultiplier,
        String severity,
        @Min(0) Integer cooldownSeconds,
        RecoveryDto recovery
) {
}
