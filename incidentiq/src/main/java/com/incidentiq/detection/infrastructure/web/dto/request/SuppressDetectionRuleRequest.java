package com.incidentiq.detection.infrastructure.web.dto.request;

import java.time.Instant;

public record SuppressDetectionRuleRequest(
        Instant suppressedUntil
) {
}
