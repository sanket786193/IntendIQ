package com.incidentiq.incident.application.port.in;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ProcessDetectedIncidentUseCase {

    ProcessingOutcome process(DetectedIncidentInput input, String topic, int partition, long offset);

    enum ProcessingOutcome {
        CREATED,
        DUPLICATE_EVENT,
        EXISTING_EPISODE
    }

    record DetectedIncidentInput(
            UUID kafkaEventId,
            UUID candidateId,
            UUID episodeId,
            UUID ruleId,
            int ruleRevision,
            UUID projectId,
            UUID serviceId,
            String environment,
            String fingerprint,
            String severity,
            String ruleType,
            double observedValue,
            double threshold,
            int windowSeconds,
            List<UUID> evidenceLogIds,
            String correlationId,
            String traceId,
            Instant detectedAt
    ) {
    }
}
