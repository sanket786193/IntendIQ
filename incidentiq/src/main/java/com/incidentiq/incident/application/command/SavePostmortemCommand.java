package com.incidentiq.incident.application.command;

import com.incidentiq.incident.domain.model.PostmortemStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record SavePostmortemCommand(
        UUID projectId,
        UUID incidentId,
        UUID actingUserId,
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
        Long expectedVersion
) {
}
