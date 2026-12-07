package com.incidentiq.rag.application.port.out;

import java.time.Duration;

public interface RagMetricsPort {

    void recordDocumentCreated(String documentType);

    void recordDocumentIndexed(String documentType);

    void recordDocumentFailed(String documentType, String failureCode);

    void recordDocumentDeleted();

    void recordIndexingDuration(Duration duration);

    void recordEmbeddingRequest(String provider);

    void recordEmbeddingFailure(String provider, String failureCode);

    void recordEmbeddingDuration(String provider, Duration duration);

    void recordEmbeddingCacheHit();

    void recordEmbeddingTokens(String provider, long inputTokens);

    void recordSearchRequest(String strategy);

    void recordSearchDuration(String strategy, Duration duration);

    void recordSearchResults(String strategy, int count);

    void recordSearchFailure(String strategy);

    void recordSemanticDuration(Duration duration);

    void recordKeywordDuration(Duration duration);

    void recordFusionDuration(Duration duration);

    void recordContextTokens(int tokens, boolean truncated);

    void recordInvalidCitation();
}
