package com.incidentiq.rag.infrastructure.web.dto.response;

import com.incidentiq.rag.application.result.KnowledgeSearchResponse;
import com.incidentiq.rag.domain.model.SearchResult;
import java.util.List;
import java.util.UUID;

public record KnowledgeSearchApiResponse(
        String strategy,
        List<SearchResultItem> results,
        int semanticHits,
        int keywordHits,
        boolean degraded,
        long retrievalDurationMs
) {
    public static KnowledgeSearchApiResponse from(KnowledgeSearchResponse r) {
        return new KnowledgeSearchApiResponse(
                r.strategy().name(),
                r.results().stream().map(SearchResultItem::from).toList(),
                r.semanticHits(),
                r.keywordHits(),
                r.degraded(),
                r.retrievalDurationMs()
        );
    }

    public record SearchResultItem(
            UUID documentId,
            UUID chunkId,
            int revision,
            String title,
            String documentType,
            String sourceType,
            String sourceResourceId,
            String section,
            Integer pageNumber,
            int rank,
            double score,
            String matchSource,
            String excerpt,
            String verificationStatus
    ) {
        public static SearchResultItem from(SearchResult s) {
            return new SearchResultItem(
                    s.documentId(),
                    s.chunkId(),
                    s.revision(),
                    s.title(),
                    s.documentType().name(),
                    s.sourceType().name(),
                    s.sourceResourceId(),
                    s.sectionHeading(),
                    s.pageNumber(),
                    s.rank(),
                    s.score(),
                    s.matchSource(),
                    s.content(),
                    s.verificationStatus().name()
            );
        }
    }
}
