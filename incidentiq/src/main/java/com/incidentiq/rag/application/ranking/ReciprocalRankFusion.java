package com.incidentiq.rag.application.ranking;

import com.incidentiq.rag.domain.model.SearchResult;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;

/**
 * Combines semantic vector and keyword FTS ranked candidate lists using
 * Reciprocal Rank Fusion: {@code RRF(doc) = sum(1.0 / (k + rank))}.
 * Resulting scores represent fused rank strength, not a calibrated probability.
 */
@Component
public class ReciprocalRankFusion {

    public List<SearchResult> fuse(
            List<SearchResult> semanticResults,
            List<SearchResult> keywordResults,
            int rrfK
    ) {
        int safeK = Math.max(1, rrfK);
        Map<UUID, FusedAccumulator> acc = new LinkedHashMap<>();

        accumulate(semanticResults, safeK, acc);
        accumulate(keywordResults, safeK, acc);

        AtomicInteger rankCounter = new AtomicInteger(1);
        return acc.values().stream()
                .sorted(Comparator
                        .comparingDouble(FusedAccumulator::score).reversed()
                        .thenComparingInt(FusedAccumulator::bestRank)
                        .thenComparing(a -> a.sample.chunkId().toString()))
                .map(a -> {
                    SearchResult s = a.sample;
                    return new SearchResult(
                            s.chunkId(),
                            s.documentId(),
                            s.documentVersionId(),
                            s.revision(),
                            s.title(),
                            s.documentType(),
                            s.sourceType(),
                            s.sourceResourceId(),
                            s.serviceId(),
                            s.environment(),
                            s.verificationStatus(),
                            s.sectionHeading(),
                            s.pageNumber(),
                            s.content(),
                            s.tokenCount(),
                            rankCounter.getAndIncrement(),
                            a.score(),
                            a.sourcesLabel()
                    );
                })
                .toList();
    }

    private void accumulate(List<SearchResult> results, int k, Map<UUID, FusedAccumulator> acc) {
        if (results == null || results.isEmpty()) {
            return;
        }
        int rank = 1;
        for (SearchResult r : results) {
            double contrib = 1.0d / (k + rank);
            FusedAccumulator entry = acc.computeIfAbsent(r.chunkId(), id -> new FusedAccumulator(r));
            entry.addContribution(contrib, rank, r.matchSource());
            rank++;
        }
    }

    private static final class FusedAccumulator {
        private final SearchResult sample;
        private double totalScore = 0.0d;
        private int bestRank = Integer.MAX_VALUE;
        private boolean fromSemantic = false;
        private boolean fromKeyword = false;

        FusedAccumulator(SearchResult sample) {
            this.sample = sample;
        }

        void addContribution(double contrib, int rank, String source) {
            totalScore += contrib;
            bestRank = Math.min(bestRank, rank);
            if ("SEMANTIC".equalsIgnoreCase(source)) {
                fromSemantic = true;
            } else if ("KEYWORD".equalsIgnoreCase(source)) {
                fromKeyword = true;
            }
        }

        double score() { return totalScore; }
        int bestRank() { return bestRank; }
        String sourcesLabel() {
            if (fromSemantic && fromKeyword) return "HYBRID(SEMANTIC+KEYWORD)";
            if (fromSemantic) return "SEMANTIC";
            if (fromKeyword) return "KEYWORD";
            return sample.matchSource();
        }
    }
}
