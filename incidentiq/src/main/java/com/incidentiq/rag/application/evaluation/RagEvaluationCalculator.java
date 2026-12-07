package com.incidentiq.rag.application.evaluation;

import com.incidentiq.rag.domain.model.SearchResult;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Deterministic retrieval quality calculator measuring Precision@K, Recall@K, MRR,
 * HitRate@K, and nDCG@K from ground-truth relevant document IDs.
 */
public final class RagEvaluationCalculator {

    private RagEvaluationCalculator() {
    }

    public static RetrievalEvaluationMetrics evaluate(
            String scenarioId,
            List<SearchResult> results,
            Set<UUID> relevantDocumentIds,
            int k,
            long latencyMs
    ) {
        int safeK = Math.max(1, k);
        List<SearchResult> top = results == null ? List.of() : results.stream().limit(safeK).toList();

        if (relevantDocumentIds == null || relevantDocumentIds.isEmpty()) {
            // Insufficient knowledge / negative scenario: passing means zero false-positive hits or low score
            return new RetrievalEvaluationMetrics(
                    scenarioId, top.isEmpty() ? 1.0 : 0.0, 1.0, 0.0, top.isEmpty(), 1.0, latencyMs
            );
        }

        int relevantRetrieved = 0;
        double reciprocalRank = 0.0d;
        double dcg = 0.0d;
        Set<UUID> seenDocs = new java.util.HashSet<>();

        for (int i = 0; i < top.size(); i++) {
            UUID docId = top.get(i).documentId();
            if (relevantDocumentIds.contains(docId) && seenDocs.add(docId)) {
                relevantRetrieved++;
                if (reciprocalRank == 0.0d) {
                    reciprocalRank = 1.0d / (i + 1);
                }
                dcg += 1.0d / (Math.log(i + 2) / Math.log(2.0d));
            }
        }

        double idcg = 0.0d;
        int idealHits = Math.min(safeK, relevantDocumentIds.size());
        for (int i = 0; i < idealHits; i++) {
            idcg += 1.0d / (Math.log(i + 2) / Math.log(2.0d));
        }

        double precision = top.isEmpty() ? 0.0d : (double) relevantRetrieved / top.size();
        double recall = (double) relevantRetrieved / relevantDocumentIds.size();
        double ndcg = idcg == 0.0d ? 0.0d : dcg / idcg;
        boolean hit = relevantRetrieved > 0;

        return new RetrievalEvaluationMetrics(scenarioId, precision, recall, reciprocalRank, hit, ndcg, latencyMs);
    }

    public record RetrievalEvaluationMetrics(
            String scenarioId,
            double precisionAtK,
            double recallAtK,
            double reciprocalRank,
            boolean hitAtK,
            double ndcgAtK,
            long latencyMs
    ) {
    }
}
