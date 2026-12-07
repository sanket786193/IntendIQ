package com.incidentiq.rag.application.command;

import com.incidentiq.rag.domain.model.DocumentType;
import com.incidentiq.rag.domain.model.RetrievalStrategy;
import java.util.Set;
import java.util.UUID;

public record SearchKnowledgeCommand(
        UUID projectId,
        UUID actingUserId,
        String query,
        RetrievalStrategy strategy,
        UUID serviceId,
        String environment,
        Set<DocumentType> documentTypes,
        Integer topK
) {
}
