package com.incidentiq.detection.domain.model;

import com.incidentiq.detection.domain.model.DetectionWindow.EvidenceSnapshot;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record DetectionCandidate(
        UUID id,
        UUID episodeId,
        UUID projectId,
        UUID serviceId,
        String environment,
        UUID ruleId,
        int ruleRevision,
        RuleType ruleType,
        String fingerprint,
        int fingerprintVersion,
        IncidentSeverity severity,
        String reason,
        double observedValue,
        String thresholdSnapshotJson,
        Instant windowStart,
        Instant windowEnd,
        long occurrenceCount,
        Instant firstDetectedAt,
        Instant lastObservedAt,
        Instant recoveredAt,
        String recoveryReason,
        EpisodeState state,
        long version,
        List<EvidenceSnapshot> evidenceReferences
) {
}
