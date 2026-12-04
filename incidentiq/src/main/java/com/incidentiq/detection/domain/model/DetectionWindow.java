package com.incidentiq.detection.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record DetectionWindow(
        Instant windowStart,
        Instant windowEnd,
        int totalSamples,
        int matchingCount,
        int latencyViolationCount,
        Long maxObservedLatencyMs,
        List<EvidenceSnapshot> evidenceSnapshots
) {
    public DetectionWindow {
        Objects.requireNonNull(windowStart, "windowStart must not be null");
        Objects.requireNonNull(windowEnd, "windowEnd must not be null");
        evidenceSnapshots = evidenceSnapshots == null ? List.of() : List.copyOf(evidenceSnapshots);
    }

    public record EvidenceSnapshot(
            UUID sourceLogId,
            String sourceEventId,
            String evidenceType,
            String sanitizedSummary,
            Instant occurredAt
    ) {
    }
}
