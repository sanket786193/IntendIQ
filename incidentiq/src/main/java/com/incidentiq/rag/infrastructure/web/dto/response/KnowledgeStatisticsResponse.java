package com.incidentiq.rag.infrastructure.web.dto.response;

import com.incidentiq.rag.application.port.out.KnowledgeRepositoryPort.KnowledgeStatisticsSummary;
import com.incidentiq.rag.domain.model.ProjectRagSettings;
import java.time.Instant;
import java.util.UUID;

public record KnowledgeStatisticsResponse(
        long totalDocuments,
        long indexedDocuments,
        long staleDocuments,
        long pendingOrIndexingJobs,
        long failedJobs,
        long totalActiveChunks,
        long totalRetrievalQueries,
        long totalEmbeddingInputTokens
) {
    public static KnowledgeStatisticsResponse from(KnowledgeStatisticsSummary s) {
        return new KnowledgeStatisticsResponse(
                s.totalDocuments(), s.indexedDocuments(), s.staleDocuments(),
                s.pendingOrIndexingJobs(), s.failedJobs(), s.totalActiveChunks(),
                s.totalRetrievalQueries(), s.totalEmbeddingInputTokens()
        );
    }

    public record ProjectRagSettingsResponse(
            UUID projectId,
            boolean ragEnabled,
            boolean autoIndexIncidents,
            String defaultStrategy,
            int topK,
            Instant updatedAt,
            long version
    ) {
        public static ProjectRagSettingsResponse from(ProjectRagSettings s) {
            return new ProjectRagSettingsResponse(
                    s.projectId(), s.ragEnabled(), s.autoIndexIncidents(),
                    s.defaultStrategy().name(), s.topK(), s.updatedAt(), s.version()
            );
        }
    }
}
