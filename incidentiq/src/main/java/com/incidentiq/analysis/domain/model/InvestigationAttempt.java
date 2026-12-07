package com.incidentiq.analysis.domain.model;

import java.time.Instant;
import java.util.UUID;

public record InvestigationAttempt(
        UUID id,
        UUID jobId,
        int attemptNumber,
        LlmProvider provider,
        String modelName,
        AttemptStatus status,
        Instant startedAt,
        Instant completedAt,
        Long durationMs,
        String providerRequestId,
        int toolCallsCount,
        String failureCode,
        String sanitizedErrorSummary
) {
}
