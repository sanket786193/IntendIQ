package com.incidentiq.rag.application.result;

import com.incidentiq.rag.domain.model.IndexingJob;
import com.incidentiq.rag.domain.model.KnowledgeDocument;
import com.incidentiq.rag.domain.model.KnowledgeDocumentVersion;

public record DocumentIngestionResult(
        KnowledgeDocument document,
        KnowledgeDocumentVersion version,
        IndexingJob indexingJob,
        boolean deduplicated
) {
}
