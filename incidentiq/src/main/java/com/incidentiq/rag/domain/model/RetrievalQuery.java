package com.incidentiq.rag.domain.model;

import java.util.Set;
import java.util.UUID;

public record RetrievalQuery(
        UUID projectId,
        String queryText,
        RetrievalStrategy strategy,
        UUID serviceId,
        String environment,
        Set<DocumentType> documentTypes,
        String exceptionTypeHint,
        int topK
) {
}
