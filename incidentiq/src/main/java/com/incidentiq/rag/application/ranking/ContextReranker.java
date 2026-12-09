package com.incidentiq.rag.application.ranking;

import com.incidentiq.rag.domain.model.RetrievalQuery;
import com.incidentiq.rag.domain.model.SearchResult;
import com.incidentiq.rag.domain.model.VerificationStatus;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;

/**
 * Explainable post-fusion reranker applying bounded domain metadata affinity
 * (exact exception type match, service/environment affinity, verification status)
 * and enforcing per-document diversity caps.
 */
@Component
public class ContextReranker {

    public List<SearchResult> rerankAndDiversify(
            List<SearchResult> candidates,
            RetrievalQuery query,
            int maxChunksPerDocument,
            int topK
    ) {
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }
        int perDocCap = Math.max(1, maxChunksPerDocument);
        int limit = Math.max(1, topK);

        List<SearchResult> scored = candidates.stream()
                .map(c -> adjustScore(c, query))
                .sorted(Comparator
                        .comparingDouble(SearchResult::score).reversed()
                        .thenComparingInt(SearchResult::rank)
                        .thenComparing(r -> r.chunkId().toString()))
                .toList();

        List<SearchResult> diversified = new ArrayList<>();
        Map<UUID, Integer> docCounts = new HashMap<>();
        AtomicInteger rankCounter = new AtomicInteger(1);

        for (SearchResult r : scored) {
            int seen = docCounts.getOrDefault(r.documentId(), 0);
            if (seen >= perDocCap) {
                continue;
            }
            docCounts.put(r.documentId(), seen + 1);
            diversified.add(new SearchResult(
                    r.chunkId(), r.documentId(), r.documentVersionId(), r.revision(),
                    r.title(), r.documentType(), r.sourceType(), r.sourceResourceId(),
                    r.serviceId(), r.environment(), r.verificationStatus(),
                    r.sectionHeading(), r.pageNumber(), r.content(), r.tokenCount(),
                    rankCounter.getAndIncrement(), r.score(), r.matchSource()
            ));
            if (diversified.size() >= limit) {
                break;
            }
        }
        return List.copyOf(diversified);
    }

    private SearchResult adjustScore(SearchResult r, RetrievalQuery query) {
        double score = r.score();
        if (query != null) {
            if (query.serviceId() != null && query.serviceId().equals(r.serviceId())) {
                score *= 1.15d;
            }
            if (query.environment() != null && r.environment() != null
                    && query.environment().equalsIgnoreCase(r.environment())) {
                score *= 1.08d;
            }
            if (query.exceptionTypeHint() != null && !query.exceptionTypeHint().isBlank()
                    && r.content().toLowerCase(Locale.ROOT).contains(query.exceptionTypeHint().toLowerCase(Locale.ROOT))) {
                score *= 1.25d;
            }
        }
        if (r.verificationStatus() == VerificationStatus.VERIFIED) {
            score *= 1.10d;
        } else if (r.verificationStatus() == VerificationStatus.STALE) {
            score *= 0.80d;
        }
        return new SearchResult(
                r.chunkId(), r.documentId(), r.documentVersionId(), r.revision(),
                r.title(), r.documentType(), r.sourceType(), r.sourceResourceId(),
                r.serviceId(), r.environment(), r.verificationStatus(),
                r.sectionHeading(), r.pageNumber(), r.content(), r.tokenCount(),
                r.rank(), score, r.matchSource()
        );
    }
}
