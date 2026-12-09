package com.incidentiq.rag.infrastructure.web.dto.response;

import com.incidentiq.rag.application.result.DocumentIngestionResult;

public record KnowledgeDocumentIngestionResponse(
        KnowledgeDocumentResponse document,
        KnowledgeDocumentVersionResponse version,
        IndexingJobResponse indexingJob,
        boolean deduplicated
) {
    public static KnowledgeDocumentIngestionResponse from(DocumentIngestionResult r) {
        return new KnowledgeDocumentIngestionResponse(
                KnowledgeDocumentResponse.from(r.document()),
                r.version() != null ? KnowledgeDocumentVersionResponse.from(r.version()) : null,
                r.indexingJob() != null ? IndexingJobResponse.from(r.indexingJob()) : null,
                r.deduplicated()
        );
    }
}
