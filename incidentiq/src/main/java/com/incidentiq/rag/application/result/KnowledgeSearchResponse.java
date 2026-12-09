package com.incidentiq.rag.application.result;

import com.incidentiq.rag.domain.model.RetrievalStrategy;
import com.incidentiq.rag.domain.model.SearchResult;
import java.util.List;

public record KnowledgeSearchResponse(
        RetrievalStrategy strategy,
        List<SearchResult> results,
        int semanticHits,
        int keywordHits,
        boolean degraded,
        long retrievalDurationMs
) {
}
