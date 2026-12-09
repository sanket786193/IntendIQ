package com.incidentiq.rag.infrastructure.config;

import com.incidentiq.analysis.application.port.out.HistoricalContextPort;
import com.incidentiq.rag.application.port.out.RagConfigPort;
import com.incidentiq.rag.application.port.out.RagMetricsPort;
import com.incidentiq.rag.application.retrieval.RetrievalQueryBuilder;
import com.incidentiq.rag.application.usecase.KnowledgeRetrievalService;
import com.incidentiq.rag.application.usecase.KnowledgeRetrievalService.InvestigationRetrievalResult;
import com.incidentiq.rag.application.chunking.HeadingAwareChunker;
import com.incidentiq.rag.domain.model.KnowledgeCitation;
import com.incidentiq.rag.domain.model.ProjectRagSettings;
import com.incidentiq.rag.domain.model.RetrievalQuery;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * Bridges Phase 08 AI analysis ({@link HistoricalContextPort}) into Phase 09 RAG retrieval
 * strictly across the public outbound port, preserving zero cyclic dependencies.
 */
@Component
@Primary
@ConditionalOnProperty(prefix = "incidentiq.rag", name = "enabled", havingValue = "true")
public class RagHistoricalContextAdapter implements HistoricalContextPort {

    private static final Logger log = LoggerFactory.getLogger(RagHistoricalContextAdapter.class);

    private final KnowledgeRetrievalService retrievalService;
    private final RetrievalQueryBuilder queryBuilder;
    private final RagConfigPort config;
    private final RagMetricsPort metrics;
    private final Clock clock;

    public RagHistoricalContextAdapter(
            KnowledgeRetrievalService retrievalService,
            RetrievalQueryBuilder queryBuilder,
            RagConfigPort config,
            RagMetricsPort metrics,
            Clock clock
    ) {
        this.retrievalService = retrievalService;
        this.queryBuilder = queryBuilder;
        this.config = config;
        this.metrics = metrics;
        this.clock = clock;
    }

    @Override
    public List<HistoricalIncidentMatch> findSimilarHistoricalIncidents(
            java.util.UUID projectId,
            java.util.UUID serviceId,
            String fingerprint,
            int maxMatches
    ) {
        return List.of();
    }

    @Override
    public HistoricalKnowledgeResult retrieveKnowledgeForInvestigation(HistoricalRetrievalRequest req) {
        if (!config.isRagEnabled() || req == null || req.projectId() == null) {
            return HistoricalKnowledgeResult.empty();
        }
        ProjectRagSettings settings = retrievalService.effectiveSettings(req.projectId(), Instant.now(clock));
        if (!settings.ragEnabled()) {
            return new HistoricalKnowledgeResult(
                    List.of(), List.of("Project-level RAG retrieval is disabled."), false, "DISABLED"
            );
        }

        String queryText = queryBuilder.buildIncidentQuery(
                req.serviceName(), req.environment(), req.incidentTitle(),
                req.exceptionType(), req.detectionReason(), req.symptomLines()
        );
        if (queryText == null || queryText.isBlank()) {
            return HistoricalKnowledgeResult.empty();
        }

        try {
            RetrievalQuery rq = new RetrievalQuery(
                    req.projectId(),
                    queryText,
                    settings.defaultStrategy(),
                    req.serviceId(),
                    req.environment(),
                    null,
                    req.exceptionType(),
                    settings.topK()
            );
            InvestigationRetrievalResult result = retrievalService.retrieveForInvestigation(req.investigationJobId(), rq);

            int tokenBudget = Math.max(200, config.maxContextTokens());
            int usedTokens = 0;
            boolean truncated = false;
            List<KnowledgeCitationSnapshot> kept = new ArrayList<>();

            for (KnowledgeCitation c : result.citations()) {
                int est = HeadingAwareChunker.estimateTokens(c.sanitizedExcerpt()) + 30;
                if (!kept.isEmpty() && usedTokens + est > tokenBudget) {
                    truncated = true;
                    break;
                }
                usedTokens += est;
                kept.add(new KnowledgeCitationSnapshot(
                        c.citationIdentifier(),
                        c.documentId(),
                        c.revision(),
                        c.chunkId(),
                        c.documentType().name(),
                        c.sourceTitle(),
                        c.sourceResourceId(),
                        c.verificationStatus().name(),
                        c.sectionOrPage(),
                        c.sanitizedExcerpt(),
                        c.score(),
                        c.retrievedAt()
                ));
            }
            metrics.recordContextTokens(usedTokens, truncated);

            List<String> limitations = new ArrayList<>();
            if (result.searchResponse().degraded()) {
                limitations.add("Semantic vector search was unavailable; retrieval degraded to keyword search only.");
            }
            if (kept.isEmpty()) {
                limitations.add("No relevant verified historical incidents or runbooks matched the current symptoms.");
            } else if (truncated) {
                limitations.add("Additional retrieved knowledge snippets were omitted to stay within context token limits.");
            }
            return new HistoricalKnowledgeResult(
                    List.copyOf(kept), List.copyOf(limitations),
                    result.searchResponse().degraded(), result.searchResponse().strategy().name()
            );
        } catch (Exception ex) {
            log.warn("RAG retrieval failed for jobId={}; continuing Phase 08 investigation without historical context: {}",
                    req.investigationJobId(), ex.getMessage());
            return new HistoricalKnowledgeResult(
                    List.of(),
                    List.of("Historical knowledge retrieval unavailable during this investigation."),
                    true,
                    "DEGRADED_NONE"
            );
        }
    }
}
