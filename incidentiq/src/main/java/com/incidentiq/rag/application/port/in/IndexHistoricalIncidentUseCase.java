package com.incidentiq.rag.application.port.in;

import java.time.Instant;
import java.util.UUID;

public interface IndexHistoricalIncidentUseCase {

    void onIncidentResolved(UUID kafkaEventId, UUID projectId, UUID incidentId, long incidentVersion, String correlationId, Instant occurredAt);

    void onIncidentReopened(UUID kafkaEventId, UUID projectId, UUID incidentId, long incidentVersion, String reason, Instant occurredAt);

    void onIncidentMerged(UUID kafkaEventId, UUID projectId, UUID sourceIncidentId, UUID targetIncidentId, long incidentVersion, Instant occurredAt);
}
