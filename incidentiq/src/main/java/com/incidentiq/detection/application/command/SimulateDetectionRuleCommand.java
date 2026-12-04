package com.incidentiq.detection.application.command;

import java.time.Instant;
import java.util.UUID;

public record SimulateDetectionRuleCommand(
        UUID projectId,
        UUID ruleId,
        UUID actingUserId,
        Instant startTime,
        Instant endTime,
        Integer maximumEvents
) {
}
