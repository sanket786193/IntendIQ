package com.incidentiq.incident.application.port.in;

import com.incidentiq.incident.application.result.IncidentAiContext;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Public cross-module query interface prepared for Phase 08 AI Root Cause Analysis
 * and Phase 09 historical incident/postmortem RAG indexing.
 */
public interface IncidentAiContextQueryPort {

    IncidentAiContext getAiContext(UUID projectId, UUID incidentId, UUID actingUserId);

    IncidentAiContext getAiContextForSystem(UUID projectId, UUID incidentId);

    default Optional<PostmortemSnapshot> findPostmortemForSystem(UUID projectId, UUID incidentId) {
        return Optional.empty();
    }

    record PostmortemSnapshot(
            UUID postmortemId,
            UUID incidentId,
            String summary,
            String impactDescription,
            String rootCause,
            String contributingFactors,
            String detectionEffectiveness,
            String mitigationActions,
            String resolutionActions,
            String lessonsLearned,
            List<String> preventiveActions,
            String status,
            Instant updatedAt
    ) {
    }
}
