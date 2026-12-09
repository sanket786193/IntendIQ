package com.incidentiq.incident.domain.model;

import com.incidentiq.incident.domain.exception.InvalidIncidentInputException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record IncidentPostmortem(
        UUID id,
        UUID incidentId,
        UUID responseCycleId,
        String summary,
        String impactDescription,
        String rootCause,
        String contributingFactors,
        String detectionEffectiveness,
        String mitigationActions,
        String resolutionActions,
        String lessonsLearned,
        List<String> preventiveActions,
        UUID followUpOwner,
        LocalDate followUpDueDate,
        PostmortemStatus status,
        UUID createdBy,
        UUID updatedBy,
        Instant createdAt,
        Instant updatedAt,
        long version
) {
    public IncidentPostmortem {
        if (summary == null || summary.isBlank()) {
            throw new InvalidIncidentInputException("Postmortem summary must not be blank");
        }
        preventiveActions = preventiveActions == null ? List.of() : List.copyOf(preventiveActions);
    }

    public IncidentPostmortem update(
            UUID responseCycleId,
            String summary,
            String impactDescription,
            String rootCause,
            String contributingFactors,
            String detectionEffectiveness,
            String mitigationActions,
            String resolutionActions,
            String lessonsLearned,
            List<String> preventiveActions,
            UUID followUpOwner,
            LocalDate followUpDueDate,
            PostmortemStatus targetStatus,
            UUID actingUserId,
            Instant now
    ) {
        if (this.status == PostmortemStatus.FINALIZED && targetStatus == PostmortemStatus.DRAFT) {
            throw new InvalidIncidentInputException("Finalized postmortem cannot revert to DRAFT");
        }
        return new IncidentPostmortem(
                id,
                incidentId,
                responseCycleId != null ? responseCycleId : this.responseCycleId,
                summary,
                impactDescription,
                rootCause,
                contributingFactors,
                detectionEffectiveness,
                mitigationActions,
                resolutionActions,
                lessonsLearned,
                preventiveActions,
                followUpOwner,
                followUpDueDate,
                targetStatus,
                createdBy,
                actingUserId,
                createdAt,
                now,
                version
        );
    }
}
