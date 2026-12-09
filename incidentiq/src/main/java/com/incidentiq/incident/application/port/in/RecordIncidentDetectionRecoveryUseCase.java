package com.incidentiq.incident.application.port.in;

import java.time.Instant;
import java.util.UUID;

public interface RecordIncidentDetectionRecoveryUseCase {

    int recordDetectionRecovery(UUID projectId, UUID episodeId, String recoveryReason, Instant recoveredAt);
}
