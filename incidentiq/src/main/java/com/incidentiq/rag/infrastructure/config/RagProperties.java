package com.incidentiq.rag.infrastructure.config;

import com.incidentiq.rag.domain.model.ChunkingMode;
import com.incidentiq.rag.domain.model.EmbeddingProviderType;
import com.incidentiq.rag.domain.model.RetrievalStrategy;
import jakarta.annotation.PostConstruct;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@Validated
@ConfigurationProperties(prefix = "incidentiq.rag")
public class RagProperties {

    private boolean enabled = false;

    @Valid
    private final Consumer consumer = new Consumer();

    @Valid
    private final Embedding embedding = new Embedding();

    @Valid
    private final Chunking chunking = new Chunking();

    @Valid
    private final Retrieval retrieval = new Retrieval();

    @Valid
    private final Indexing indexing = new Indexing();

    @Valid
    private final Documents documents = new Documents();

    @Valid
    private final Evaluation evaluation = new Evaluation();

    @PostConstruct
    void validateSelectedProvider() {
        EmbeddingProviderType selected = EmbeddingProviderType.fromString(embedding.getProvider());
        if (enabled && selected == EmbeddingProviderType.OPENAI
                && (embedding.getOpenaiApiKey() == null || embedding.getOpenaiApiKey().isBlank())) {
            throw new IllegalStateException(
                    "OPENAI_API_KEY (incidentiq.rag.embedding.openai-api-key) is required when incidentiq.rag.enabled=true and embedding.provider=openai"
            );
        }
        if (enabled && selected == EmbeddingProviderType.OLLAMA
                && (embedding.getOllamaBaseUrl() == null || embedding.getOllamaBaseUrl().isBlank())) {
            throw new IllegalStateException("OLLAMA_BASE_URL is required when embedding.provider=ollama");
        }
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public Consumer getConsumer() { return consumer; }
    public Embedding getEmbedding() { return embedding; }
    public Chunking getChunking() { return chunking; }
    public Retrieval getRetrieval() { return retrieval; }
    public Indexing getIndexing() { return indexing; }
    public Documents getDocuments() { return documents; }
    public Evaluation getEvaluation() { return evaluation; }

    public static class Consumer {
        @NotBlank
        private String indexingGroupId = "incidentiq-knowledge-indexing-v1";
        @NotBlank
        private String historicalGroupId = "incidentiq-historical-knowledge-v1";
        @Min(1) @Max(16)
        private int concurrency = 2;

        public String getIndexingGroupId() { return indexingGroupId; }
        public void setIndexingGroupId(String indexingGroupId) { this.indexingGroupId = indexingGroupId; }
        public String getHistoricalGroupId() { return historicalGroupId; }
        public void setHistoricalGroupId(String historicalGroupId) { this.historicalGroupId = historicalGroupId; }
        public int getConcurrency() { return concurrency; }
        public void setConcurrency(int concurrency) { this.concurrency = concurrency; }
    }

    public static class Embedding {
        @NotBlank
        private String provider = "ollama";
        private String ollamaBaseUrl = "http://localhost:11434";
        private String ollamaModel = "nomic-embed-text";
        private String openaiApiKey = "";
        private String openaiBaseUrl = "https://api.openai.com";
        private String openaiModel = "text-embedding-3-small";
        @Min(16) @Max(8192)
        private int dimensions = 768;
        @NotBlank
        private String preprocessingVersion = "v1";
        @Min(1) @Max(256)
        private int batchSize = 32;
        @Min(1) @Max(16)
        private int maxConcurrentRequests = 2;
        @NotNull
        private Duration requestTimeout = Duration.ofSeconds(60);
        @NotNull @DecimalMin("0.0")
        private BigDecimal openaiInputPer1kUsd = new BigDecimal("0.00002");

        public String getProvider() { return provider; }
        public void setProvider(String provider) { this.provider = provider; }
        public String getOllamaBaseUrl() { return ollamaBaseUrl; }
        public void setOllamaBaseUrl(String ollamaBaseUrl) { this.ollamaBaseUrl = ollamaBaseUrl; }
        public String getOllamaModel() { return ollamaModel; }
        public void setOllamaModel(String ollamaModel) { this.ollamaModel = ollamaModel; }
        public String getOpenaiApiKey() { return openaiApiKey; }
        public void setOpenaiApiKey(String openaiApiKey) { this.openaiApiKey = openaiApiKey; }
        public String getOpenaiBaseUrl() { return openaiBaseUrl; }
        public void setOpenaiBaseUrl(String openaiBaseUrl) { this.openaiBaseUrl = openaiBaseUrl; }
        public String getOpenaiModel() { return openaiModel; }
        public void setOpenaiModel(String openaiModel) { this.openaiModel = openaiModel; }
        public int getDimensions() { return dimensions; }
        public void setDimensions(int dimensions) { this.dimensions = dimensions; }
        public String getPreprocessingVersion() { return preprocessingVersion; }
        public void setPreprocessingVersion(String preprocessingVersion) { this.preprocessingVersion = preprocessingVersion; }
        public int getBatchSize() { return batchSize; }
        public void setBatchSize(int batchSize) { this.batchSize = batchSize; }
        public int getMaxConcurrentRequests() { return maxConcurrentRequests; }
        public void setMaxConcurrentRequests(int maxConcurrentRequests) { this.maxConcurrentRequests = maxConcurrentRequests; }
        public Duration getRequestTimeout() { return requestTimeout; }
        public void setRequestTimeout(Duration requestTimeout) { this.requestTimeout = requestTimeout; }
        public BigDecimal getOpenaiInputPer1kUsd() { return openaiInputPer1kUsd; }
        public void setOpenaiInputPer1kUsd(BigDecimal openaiInputPer1kUsd) { this.openaiInputPer1kUsd = openaiInputPer1kUsd; }
    }

    public static class Chunking {
        @NotNull
        private ChunkingMode strategy = ChunkingMode.HEADING_AWARE;
        @Min(50) @Max(4000)
        private int targetTokens = 500;
        @Min(0) @Max(1000)
        private int overlapTokens = 75;
        @Min(100) @Max(8000)
        private int maxChunkTokens = 1000;
        @Min(1) @Max(10000)
        private int maxChunksPerDocument = 2000;

        public ChunkingMode getStrategy() { return strategy; }
        public void setStrategy(ChunkingMode strategy) { this.strategy = strategy; }
        public int getTargetTokens() { return targetTokens; }
        public void setTargetTokens(int targetTokens) { this.targetTokens = targetTokens; }
        public int getOverlapTokens() { return overlapTokens; }
        public void setOverlapTokens(int overlapTokens) { this.overlapTokens = overlapTokens; }
        public int getMaxChunkTokens() { return maxChunkTokens; }
        public void setMaxChunkTokens(int maxChunkTokens) { this.maxChunkTokens = maxChunkTokens; }
        public int getMaxChunksPerDocument() { return maxChunksPerDocument; }
        public void setMaxChunksPerDocument(int maxChunksPerDocument) { this.maxChunksPerDocument = maxChunksPerDocument; }
    }

    public static class Retrieval {
        @NotNull
        private RetrievalStrategy defaultStrategy = RetrievalStrategy.HYBRID;
        @Min(1) @Max(200)
        private int semanticCandidateCount = 30;
        @Min(1) @Max(200)
        private int keywordCandidateCount = 30;
        @Min(1) @Max(50)
        private int topK = 5;
        @Min(1) @Max(500)
        private int rrfK = 60;
        @Min(1) @Max(20)
        private int maxChunksPerDocument = 3;
        @Min(200) @Max(32000)
        private int maxContextTokens = 3000;
        @NotNull
        private Duration queryTimeout = Duration.ofSeconds(5);

        public RetrievalStrategy getDefaultStrategy() { return defaultStrategy; }
        public void setDefaultStrategy(RetrievalStrategy defaultStrategy) { this.defaultStrategy = defaultStrategy; }
        public int getSemanticCandidateCount() { return semanticCandidateCount; }
        public void setSemanticCandidateCount(int semanticCandidateCount) { this.semanticCandidateCount = semanticCandidateCount; }
        public int getKeywordCandidateCount() { return keywordCandidateCount; }
        public void setKeywordCandidateCount(int keywordCandidateCount) { this.keywordCandidateCount = keywordCandidateCount; }
        public int getTopK() { return topK; }
        public void setTopK(int topK) { this.topK = topK; }
        public int getRrfK() { return rrfK; }
        public void setRrfK(int rrfK) { this.rrfK = rrfK; }
        public int getMaxChunksPerDocument() { return maxChunksPerDocument; }
        public void setMaxChunksPerDocument(int maxChunksPerDocument) { this.maxChunksPerDocument = maxChunksPerDocument; }
        public int getMaxContextTokens() { return maxContextTokens; }
        public void setMaxContextTokens(int maxContextTokens) { this.maxContextTokens = maxContextTokens; }
        public Duration getQueryTimeout() { return queryTimeout; }
        public void setQueryTimeout(Duration queryTimeout) { this.queryTimeout = queryTimeout; }
    }

    public static class Indexing {
        @Min(1) @Max(16)
        private int maxConcurrentJobs = 2;
        @NotNull
        private Duration pollInterval = Duration.ofSeconds(2);
        @NotNull
        private Duration leaseDuration = Duration.ofSeconds(120);
        @Min(1) @Max(10)
        private int maxAttempts = 3;
        @NotNull
        private Duration initialBackoff = Duration.ofSeconds(5);
        @NotNull
        private Duration maxBackoff = Duration.ofMinutes(5);
        @Min(1)
        private int maxQueuedJobs = 1000;
        private boolean historicalAutoIndexEnabled = true;

        public int getMaxConcurrentJobs() { return maxConcurrentJobs; }
        public void setMaxConcurrentJobs(int maxConcurrentJobs) { this.maxConcurrentJobs = maxConcurrentJobs; }
        public Duration getPollInterval() { return pollInterval; }
        public void setPollInterval(Duration pollInterval) { this.pollInterval = pollInterval; }
        public Duration getLeaseDuration() { return leaseDuration; }
        public void setLeaseDuration(Duration leaseDuration) { this.leaseDuration = leaseDuration; }
        public int getMaxAttempts() { return maxAttempts; }
        public void setMaxAttempts(int maxAttempts) { this.maxAttempts = maxAttempts; }
        public Duration getInitialBackoff() { return initialBackoff; }
        public void setInitialBackoff(Duration initialBackoff) { this.initialBackoff = initialBackoff; }
        public Duration getMaxBackoff() { return maxBackoff; }
        public void setMaxBackoff(Duration maxBackoff) { this.maxBackoff = maxBackoff; }
        public int getMaxQueuedJobs() { return maxQueuedJobs; }
        public void setMaxQueuedJobs(int maxQueuedJobs) { this.maxQueuedJobs = maxQueuedJobs; }
        public boolean isHistoricalAutoIndexEnabled() { return historicalAutoIndexEnabled; }
        public void setHistoricalAutoIndexEnabled(boolean historicalAutoIndexEnabled) { this.historicalAutoIndexEnabled = historicalAutoIndexEnabled; }
    }

    public static class Documents {
        @Min(1024)
        private long maxUploadBytes = 10_485_760L;
        @Min(1000)
        private int maxExtractedCharacters = 1_000_000;
        @NotNull
        private Duration parserTimeout = Duration.ofSeconds(10);

        public long getMaxUploadBytes() { return maxUploadBytes; }
        public void setMaxUploadBytes(long maxUploadBytes) { this.maxUploadBytes = maxUploadBytes; }
        public int getMaxExtractedCharacters() { return maxExtractedCharacters; }
        public void setMaxExtractedCharacters(int maxExtractedCharacters) { this.maxExtractedCharacters = maxExtractedCharacters; }
        public Duration getParserTimeout() { return parserTimeout; }
        public void setParserTimeout(Duration parserTimeout) { this.parserTimeout = parserTimeout; }
    }

    public static class Evaluation {
        private boolean liveProviderEnabled = false;
        public boolean isLiveProviderEnabled() { return liveProviderEnabled; }
        public void setLiveProviderEnabled(boolean liveProviderEnabled) { this.liveProviderEnabled = liveProviderEnabled; }
    }
}
