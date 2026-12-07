package com.incidentiq.analysis.domain.event;

import java.time.Instant;
import java.util.UUID;

public record AnalysisLifecycleDomainEvent(
        String eventType,
        UUID jobId,
        UUID analysisId,
        UUID incidentId,
        UUID projectId,
        UUID serviceId,
        String environment,
        String triggerType,
        String investigationType,
        String status,
        String analysisStatus,
        Integer hypothesisCount,
        String failureCode,
        Integer attemptCount,
        String provider,
        String modelName,
        String promptVersion,
        long jobVersion,
        String correlationId,
        UUID causationId,
        Instant occurredAt
) {
}
