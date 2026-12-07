package com.incidentiq.rag.infrastructure.config;

import com.incidentiq.rag.application.port.out.RagConfigPort;
import com.incidentiq.rag.domain.model.ChunkingMode;
import com.incidentiq.rag.domain.model.EmbeddingProviderType;
import com.incidentiq.rag.domain.model.RetrievalStrategy;
import java.math.BigDecimal;
import java.time.Duration;
import org.springframework.stereotype.Component;

@Component
public class RagConfigAdapter implements RagConfigPort {

    private final RagProperties props;

    public RagConfigAdapter(RagProperties props) {
        this.props = props;
    }

    @Override public boolean isRagEnabled() { return props.isEnabled(); }
    @Override public String indexingConsumerGroupId() { return props.getConsumer().getIndexingGroupId(); }
    @Override public String historicalConsumerGroupId() { return props.getConsumer().getHistoricalGroupId(); }
    @Override public int consumerConcurrency() { return props.getConsumer().getConcurrency(); }
    @Override public EmbeddingProviderType embeddingProvider() { return EmbeddingProviderType.fromString(props.getEmbedding().getProvider()); }
    @Override public String ollamaBaseUrl() { return props.getEmbedding().getOllamaBaseUrl(); }
    @Override public String ollamaEmbeddingModel() { return props.getEmbedding().getOllamaModel(); }
    @Override public String openAiApiKey() { return props.getEmbedding().getOpenaiApiKey(); }
    @Override public String openAiBaseUrl() { return props.getEmbedding().getOpenaiBaseUrl(); }
    @Override public String openAiEmbeddingModel() { return props.getEmbedding().getOpenaiModel(); }
    @Override public int embeddingDimensions() { return props.getEmbedding().getDimensions(); }
    @Override public String preprocessingVersion() { return props.getEmbedding().getPreprocessingVersion(); }
    @Override public int embeddingBatchSize() { return props.getEmbedding().getBatchSize(); }
    @Override public int embeddingMaxConcurrentRequests() { return props.getEmbedding().getMaxConcurrentRequests(); }
    @Override public Duration embeddingTimeout() { return props.getEmbedding().getRequestTimeout(); }
    @Override public BigDecimal openAiEmbeddingInputCostPer1kUsd() { return props.getEmbedding().getOpenaiInputPer1kUsd(); }
    @Override public ChunkingMode chunkingMode() { return props.getChunking().getStrategy(); }
    @Override public int chunkTargetTokens() { return props.getChunking().getTargetTokens(); }
    @Override public int chunkOverlapTokens() { return props.getChunking().getOverlapTokens(); }
    @Override public int maxChunkTokens() { return props.getChunking().getMaxChunkTokens(); }
    @Override public int maxChunksPerDocument() { return props.getChunking().getMaxChunksPerDocument(); }
    @Override public RetrievalStrategy defaultRetrievalStrategy() { return props.getRetrieval().getDefaultStrategy(); }
    @Override public int semanticCandidateCount() { return props.getRetrieval().getSemanticCandidateCount(); }
    @Override public int keywordCandidateCount() { return props.getRetrieval().getKeywordCandidateCount(); }
    @Override public int defaultTopK() { return props.getRetrieval().getTopK(); }
    @Override public int rrfK() { return props.getRetrieval().getRrfK(); }
    @Override public int maxChunksPerDocumentInResults() { return props.getRetrieval().getMaxChunksPerDocument(); }
    @Override public int maxContextTokens() { return props.getRetrieval().getMaxContextTokens(); }
    @Override public Duration queryTimeout() { return props.getRetrieval().getQueryTimeout(); }
    @Override public int maxConcurrentIndexingJobs() { return props.getIndexing().getMaxConcurrentJobs(); }
    @Override public Duration indexingPollInterval() { return props.getIndexing().getPollInterval(); }
    @Override public Duration indexingLeaseDuration() { return props.getIndexing().getLeaseDuration(); }
    @Override public int indexingMaxAttempts() { return props.getIndexing().getMaxAttempts(); }
    @Override public Duration indexingInitialBackoff() { return props.getIndexing().getInitialBackoff(); }
    @Override public Duration indexingMaxBackoff() { return props.getIndexing().getMaxBackoff(); }
    @Override public int indexingMaxBacklog() { return props.getIndexing().getMaxQueuedJobs(); }
    @Override public boolean isHistoricalAutoIndexEnabled() { return props.getIndexing().isHistoricalAutoIndexEnabled(); }
    @Override public long maxUploadBytes() { return props.getDocuments().getMaxUploadBytes(); }
    @Override public int maxExtractedCharacters() { return props.getDocuments().getMaxExtractedCharacters(); }
    @Override public Duration parserTimeout() { return props.getDocuments().getParserTimeout(); }
    @Override public boolean isLiveEvaluationEnabled() { return props.getEvaluation().isLiveProviderEnabled(); }
}
