package com.incidentiq.rag.application.usecase;

import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.application.result.ProjectAccessContext;
import com.incidentiq.project.domain.exception.ProjectArchivedException;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectStatus;
import com.incidentiq.rag.application.command.SearchKnowledgeCommand;
import com.incidentiq.rag.application.command.UpdateProjectRagSettingsCommand;
import com.incidentiq.rag.application.port.in.SearchKnowledgeUseCase;
import com.incidentiq.rag.application.port.out.EmbeddingProviderPort;
import com.incidentiq.rag.application.port.out.EmbeddingProviderPort.EmbeddingResult;
import com.incidentiq.rag.application.port.out.KeywordSearchPort;
import com.incidentiq.rag.application.port.out.KnowledgeRepositoryPort;
import com.incidentiq.rag.application.port.out.RagConfigPort;
import com.incidentiq.rag.application.port.out.RagMetricsPort;
import com.incidentiq.rag.application.port.out.VectorSearchPort;
import com.incidentiq.rag.application.ranking.ContextReranker;
import com.incidentiq.rag.application.ranking.ReciprocalRankFusion;
import com.incidentiq.rag.application.result.KnowledgeSearchResponse;
import com.incidentiq.rag.domain.exception.EmbeddingProviderException;
import com.incidentiq.rag.domain.exception.InvalidRagInputException;
import com.incidentiq.rag.domain.model.EmbeddingModelDescriptor;
import com.incidentiq.rag.domain.model.EmbeddingProviderType;
import com.incidentiq.rag.domain.model.KnowledgeCitation;
import com.incidentiq.rag.domain.model.ProjectRagSettings;
import com.incidentiq.rag.domain.model.RetrievalQuery;
import com.incidentiq.rag.domain.model.RetrievalStrategy;
import com.incidentiq.rag.domain.model.SearchResult;
import com.incidentiq.rag.domain.service.ChecksumCalculator;
import com.incidentiq.rag.domain.service.DocumentSanitizer;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Project-scoped knowledge retrieval service executing semantic pgvector search,
 * PostgreSQL FTS keyword search, Reciprocal Rank Fusion, explainable reranking,
 * graceful fallback when embedding infrastructure is unavailable, and citation persistence.
 */
@Service
public class KnowledgeRetrievalService implements SearchKnowledgeUseCase {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeRetrievalService.class);

    private final KnowledgeRepositoryPort repository;
    private final VectorSearchPort vectorSearchPort;
    private final KeywordSearchPort keywordSearchPort;
    private final List<EmbeddingProviderPort> embeddingProviders;
    private final ReciprocalRankFusion rrf;
    private final ContextReranker reranker;
    private final ProjectAccessPort projectAccessPort;
    private final RagConfigPort config;
    private final RagMetricsPort metrics;
    private final RecordResourceAuditUseCase auditUseCase;
    private final Clock clock;

    public KnowledgeRetrievalService(
            KnowledgeRepositoryPort repository,
            VectorSearchPort vectorSearchPort,
            KeywordSearchPort keywordSearchPort,
            List<EmbeddingProviderPort> embeddingProviders,
            ReciprocalRankFusion rrf,
            ContextReranker reranker,
            ProjectAccessPort projectAccessPort,
            RagConfigPort config,
            RagMetricsPort metrics,
            RecordResourceAuditUseCase auditUseCase,
            Clock clock
    ) {
        this.repository = repository;
        this.vectorSearchPort = vectorSearchPort;
        this.keywordSearchPort = keywordSearchPort;
        this.embeddingProviders = embeddingProviders;
        this.rrf = rrf;
        this.reranker = reranker;
        this.projectAccessPort = projectAccessPort;
        this.config = config;
        this.metrics = metrics;
        this.auditUseCase = auditUseCase;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public KnowledgeSearchResponse search(SearchKnowledgeCommand cmd) {
        projectAccessPort.requireAccess(cmd.projectId(), cmd.actingUserId(), ProjectPermission.VIEW_KNOWLEDGE);
        String cleanQuery = DocumentSanitizer.sanitizeSingleLine(cmd.query(), 1000);
        if (cleanQuery == null || cleanQuery.isBlank()) {
            throw new InvalidRagInputException("Search query must not be blank");
        }
        RetrievalStrategy strategy = cmd.strategy() != null ? cmd.strategy() : config.defaultRetrievalStrategy();
        int topK = cmd.topK() != null ? Math.min(Math.max(1, cmd.topK()), 20) : config.defaultTopK();

        RetrievalQuery rq = new RetrievalQuery(
                cmd.projectId(), cleanQuery, strategy, cmd.serviceId(), cmd.environment(),
                cmd.documentTypes(), null, topK
        );
        KnowledgeSearchResponse response = executeRetrieval(rq, null);
        auditUseCase.record(
                cmd.actingUserId(), cmd.projectId(), cmd.serviceId(),
                ResourceAuditAction.KNOWLEDGE_SEARCH_EXECUTED, "KNOWLEDGE_SEARCH", cmd.projectId(),
                AuditOutcome.SUCCESS, Map.of("strategy", strategy.name(), "results", response.results().size())
        );
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public ProjectRagSettings getSettings(UUID projectId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_KNOWLEDGE);
        return effectiveSettings(projectId, Instant.now(clock));
    }

    @Override
    @Transactional
    public ProjectRagSettings updateSettings(UpdateProjectRagSettingsCommand cmd) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                cmd.projectId(), cmd.actingUserId(), ProjectPermission.CONFIGURE_RAG
        );
        if (access.projectStatus() == ProjectStatus.ARCHIVED) {
            throw new ProjectArchivedException("Archived projects do not allow RAG settings changes");
        }
        Instant now = Instant.now(clock);
        ProjectRagSettings current = effectiveSettings(cmd.projectId(), now);
        int topK = cmd.topK() != null ? cmd.topK() : current.topK();
        if (topK < 1 || topK > 20) {
            throw new InvalidRagInputException("topK must be between 1 and 20");
        }
        ProjectRagSettings updated = new ProjectRagSettings(
                cmd.projectId(),
                cmd.ragEnabled() != null ? cmd.ragEnabled() : current.ragEnabled(),
                cmd.autoIndexIncidents() != null ? cmd.autoIndexIncidents() : current.autoIndexIncidents(),
                cmd.defaultStrategy() != null ? cmd.defaultStrategy() : current.defaultStrategy(),
                topK,
                cmd.actingUserId(),
                current.createdAt(),
                now,
                current.version()
        );
        ProjectRagSettings saved = repository.upsertProjectSettings(updated);
        auditUseCase.record(
                cmd.actingUserId(), cmd.projectId(), null,
                ResourceAuditAction.KNOWLEDGE_CONFIG_UPDATED, "PROJECT_RAG_SETTINGS", cmd.projectId(),
                AuditOutcome.SUCCESS, Map.of("ragEnabled", saved.ragEnabled(), "strategy", saved.defaultStrategy().name())
        );
        return saved;
    }

    @Transactional
    public InvestigationRetrievalResult retrieveForInvestigation(UUID investigationJobId, RetrievalQuery query) {
        KnowledgeSearchResponse response = executeRetrieval(query, investigationJobId);
        List<KnowledgeCitation> citations = assignCitations(response.results(), Instant.now(clock));

        if (investigationJobId != null) {
            repository.saveRetrievalRecordAndCitations(
                    UUID.randomUUID(),
                    investigationJobId,
                    query.projectId(),
                    ChecksumCalculator.sha256Hex(query.queryText()),
                    response.strategy().name(),
                    citations.size(),
                    response.semanticHits(),
                    response.keywordHits(),
                    response.degraded(),
                    response.retrievalDurationMs(),
                    citations,
                    Instant.now(clock)
            );
        }
        return new InvestigationRetrievalResult(response, citations);
    }

    public ProjectRagSettings effectiveSettings(UUID projectId, Instant now) {
        return repository.findProjectSettings(projectId)
                .orElse(new ProjectRagSettings(
                        projectId, true, config.isHistoricalAutoIndexEnabled(),
                        config.defaultRetrievalStrategy(), config.defaultTopK(),
                        null, now, now, 0L
                ));
    }

    private KnowledgeSearchResponse executeRetrieval(RetrievalQuery query, UUID investigationJobId) {
        long startNanos = System.nanoTime();
        RetrievalStrategy strategy = query.strategy();
        metrics.recordSearchRequest(strategy.name());

        List<SearchResult> semanticResults = List.of();
        List<SearchResult> keywordResults = List.of();
        boolean degraded = false;

        if (strategy == RetrievalStrategy.SEMANTIC || strategy == RetrievalStrategy.HYBRID) {
            try {
                EmbeddingProviderPort provider = resolveProvider();
                EmbeddingModelDescriptor model = provider.describeModel();
                EmbeddingResult queryEmb = provider.embed(query.queryText());
                if (queryEmb.inputTokens() != null && queryEmb.inputTokens() > 0) {
                    metrics.recordEmbeddingTokens(model.provider().name(), queryEmb.inputTokens());
                    repository.insertEmbeddingUsage(
                            null, query.projectId(), "QUERY", model.provider().name(),
                            model.modelName(), queryEmb.inputTokens(), null, queryEmb.usageSource(), Instant.now(clock)
                    );
                }
                long semStart = System.nanoTime();
                semanticResults = vectorSearchPort.semanticSearch(
                        query.projectId(),
                        queryEmb.vector(),
                        model,
                        query.serviceId(),
                        query.environment(),
                        query.documentTypes(),
                        config.semanticCandidateCount()
                );
                metrics.recordSemanticDuration(Duration.ofNanos(System.nanoTime() - semStart));
            } catch (Exception ex) {
                if (strategy == RetrievalStrategy.SEMANTIC) {
                    metrics.recordSearchFailure(strategy.name());
                    throw ex;
                }
                degraded = true;
                log.warn("Semantic retrieval failed in HYBRID mode for projectId={}; degrading to KEYWORD: {}",
                        query.projectId(), ex.getMessage());
            }
        }

        if (strategy == RetrievalStrategy.KEYWORD || strategy == RetrievalStrategy.HYBRID) {
            long kwStart = System.nanoTime();
            keywordResults = keywordSearchPort.keywordSearch(
                    query.projectId(),
                    query.queryText(),
                    query.serviceId(),
                    query.environment(),
                    query.documentTypes(),
                    config.keywordCandidateCount()
            );
            metrics.recordKeywordDuration(Duration.ofNanos(System.nanoTime() - kwStart));
        }

        List<SearchResult> merged;
        if (strategy == RetrievalStrategy.SEMANTIC) {
            merged = semanticResults;
        } else if (strategy == RetrievalStrategy.KEYWORD) {
            merged = keywordResults;
        } else {
            long fusStart = System.nanoTime();
            merged = rrf.fuse(semanticResults, keywordResults, config.rrfK());
            metrics.recordFusionDuration(Duration.ofNanos(System.nanoTime() - fusStart));
        }

        List<SearchResult> finalResults = reranker.rerankAndDiversify(
                merged, query, config.maxChunksPerDocumentInResults(), query.topK()
        );
        Duration total = Duration.ofNanos(System.nanoTime() - startNanos);
        metrics.recordSearchDuration(strategy.name(), total);
        metrics.recordSearchResults(strategy.name(), finalResults.size());

        return new KnowledgeSearchResponse(
                strategy, finalResults, semanticResults.size(), keywordResults.size(), degraded, total.toMillis()
        );
    }

    private List<KnowledgeCitation> assignCitations(List<SearchResult> results, Instant now) {
        int hIdx = 1;
        int kIdx = 1;
        List<KnowledgeCitation> citations = new ArrayList<>();
        for (SearchResult r : results) {
            String prefix = r.documentType().citationPrefix();
            String citId = "H".equals(prefix) ? ("H" + (hIdx++)) : ("K" + (kIdx++));
            String secPage = formatSectionOrPage(r.sectionHeading(), r.pageNumber());
            citations.add(new KnowledgeCitation(
                    citId,
                    r.documentId(),
                    r.revision(),
                    r.chunkId(),
                    r.documentType(),
                    r.title(),
                    r.sourceResourceId(),
                    r.verificationStatus(),
                    secPage,
                    DocumentSanitizer.sanitizeAndBound(r.content(), 1000),
                    r.score(),
                    now
            ));
        }
        return List.copyOf(citations);
    }

    private String formatSectionOrPage(String section, Integer page) {
        if (section != null && page != null) {
            return section + " (p." + page + ")";
        }
        if (section != null) {
            return section;
        }
        return page != null ? "Page " + page : null;
    }

    private EmbeddingProviderPort resolveProvider() {
        EmbeddingProviderType selected = config.embeddingProvider();
        return embeddingProviders.stream()
                .filter(p -> p.supports(selected))
                .findFirst()
                .orElseThrow(() -> new EmbeddingProviderException(
                        "UNSUPPORTED_EMBEDDING_PROVIDER",
                        "No embedding adapter registered for provider " + selected,
                        false, null, null
                ));
    }

    public record InvestigationRetrievalResult(
            KnowledgeSearchResponse searchResponse,
            List<KnowledgeCitation> citations
    ) {
    }
}
