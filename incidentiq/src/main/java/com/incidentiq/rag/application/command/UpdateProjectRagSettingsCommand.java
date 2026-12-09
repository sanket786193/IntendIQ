package com.incidentiq.rag.application.command;

import com.incidentiq.rag.domain.model.RetrievalStrategy;
import java.util.UUID;

public record UpdateProjectRagSettingsCommand(
        UUID projectId,
        UUID actingUserId,
        Boolean ragEnabled,
        Boolean autoIndexIncidents,
        RetrievalStrategy defaultStrategy,
        Integer topK
) {
}
