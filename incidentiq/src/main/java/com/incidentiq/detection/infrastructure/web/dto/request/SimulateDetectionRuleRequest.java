package com.incidentiq.detection.infrastructure.web.dto.request;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

public record SimulateDetectionRuleRequest(
        @NotNull Instant startTime,
        @NotNull Instant endTime,
        Integer maximumEvents
) {
}
