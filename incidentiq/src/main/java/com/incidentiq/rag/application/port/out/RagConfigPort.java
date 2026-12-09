package com.incidentiq.rag.application.port.out;

import com.incidentiq.rag.domain.model.ChunkingMode;
import com.incidentiq.rag.domain.model.EmbeddingProviderType;
import com.incidentiq.rag.domain.model.RetrievalStrategy;
import java.math.BigDecimal;
import java.time.Duration;

public interface RagConfigPort {

    boolean isRagEnabled();

    String indexingConsumerGroupId();

    String historicalConsumerGroupId();

    int consumerConcurrency();

    EmbeddingProviderType embeddingProvider();

    String ollamaBaseUrl();

    String ollamaEmbeddingModel();

    String openAiApiKey();

    String openAiBaseUrl();

    String openAiEmbeddingModel();

    int embeddingDimensions();

    String preprocessingVersion();

    int embeddingBatchSize();

    int embeddingMaxConcurrentRequests();

    Duration embeddingTimeout();

    BigDecimal openAiEmbeddingInputCostPer1kUsd();

    ChunkingMode chunkingMode();

    int chunkTargetTokens();

    int chunkOverlapTokens();

    int maxChunkTokens();

    int maxChunksPerDocument();

    RetrievalStrategy defaultRetrievalStrategy();

    int semanticCandidateCount();

    int keywordCandidateCount();

    int defaultTopK();

    int rrfK();

    int maxChunksPerDocumentInResults();

    int maxContextTokens();

    Duration queryTimeout();

    int maxConcurrentIndexingJobs();

    Duration indexingPollInterval();

    Duration indexingLeaseDuration();

    int indexingMaxAttempts();

    Duration indexingInitialBackoff();

    Duration indexingMaxBackoff();

    int indexingMaxBacklog();

    boolean isHistoricalAutoIndexEnabled();

    long maxUploadBytes();

    int maxExtractedCharacters();

    Duration parserTimeout();

    boolean isLiveEvaluationEnabled();
}
