package com.incidentiq.detection.infrastructure.web.dto.response;

import com.incidentiq.detection.application.result.DetectionCandidateResult;
import com.incidentiq.detection.domain.model.EpisodeState;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import com.incidentiq.detection.domain.model.RuleType;
import java.time.Instant;
import java.util.UUID;

public record DetectionCandidateResponse(
        UUID id,
        UUID episodeId,
        UUID projectId,
        UUID serviceId,
        String serviceName,
        String environment,
        UUID ruleId,
        int ruleRevision,
        RuleType ruleType,
        String fingerprint,
        int fingerprintVersion,
        IncidentSeverity severity,
        EpisodeState state,
        String reason,
        double observedValue,
        double threshold,
        long occurrenceCount,
        Instant windowStart,
        Instant windowEnd,
        Instant firstDetectedAt,
        Instant lastObservedAt,
        Instant recoveredAt,
        String recoveryReason
) {
    public static DetectionCandidateResponse from(DetectionCandidateResult c) {
        return new DetectionCandidateResponse(
                c.id(), c.episodeId(), c.projectId(), c.serviceId(), c.serviceName(), c.environment(),
                c.ruleId(), c.ruleRevision(), c.ruleType(), c.fingerprint(), c.fingerprintVersion(),
                c.severity(), c.state(), c.reason(), c.observedValue(), c.configuredThreshold(),
                c.occurrenceCount(), c.windowStart(), c.windowEnd(), c.firstDetectedAt(),
                c.lastObservedAt(), c.recoveredAt(), c.recoveryReason()
        );
    }
}
