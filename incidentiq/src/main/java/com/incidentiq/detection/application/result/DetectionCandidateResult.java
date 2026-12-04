package com.incidentiq.detection.application.result;

import com.incidentiq.detection.domain.model.EpisodeState;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import com.incidentiq.detection.domain.model.RuleType;
import java.time.Instant;
import java.util.UUID;

public record DetectionCandidateResult(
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
        double configuredThreshold,
        long occurrenceCount,
        Instant windowStart,
        Instant windowEnd,
        Instant firstDetectedAt,
        Instant lastObservedAt,
        Instant recoveredAt,
        String recoveryReason
) {
}
