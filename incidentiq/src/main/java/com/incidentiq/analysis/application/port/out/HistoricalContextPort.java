package com.incidentiq.analysis.application.port.out;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Outbound RAG extension boundary separating {@code com.incidentiq.analysis} from {@code com.incidentiq.rag}.
 * Implemented by {@code NoOpHistoricalContextAdapter} when RAG is disabled and overridden by
 * {@code RagHistoricalContextAdapter} in Phase 09.
 */
public interface HistoricalContextPort {

    List<HistoricalIncidentMatch> findSimilarHistoricalIncidents(
            UUID projectId,
            UUID serviceId,
            String fingerprint,
            int maxMatches
    );

    default HistoricalKnowledgeResult retrieveKnowledgeForInvestigation(HistoricalRetrievalRequest request) {
        return HistoricalKnowledgeResult.empty();
    }

    record HistoricalIncidentMatch(
            UUID incidentId,
            String reference,
            String confirmedRootCause,
            String remediationSummary,
            Instant resolvedAt
    ) {
    }

    record HistoricalRetrievalRequest(
            UUID projectId,
            UUID investigationJobId,
            UUID serviceId,
            String environment,
            String incidentTitle,
            String serviceName,
            String exceptionType,
            String detectionReason,
            List<String> symptomLines
    ) {
    }

    record KnowledgeCitationSnapshot(
            String citationId,
            UUID documentId,
            int revision,
            UUID chunkId,
            String documentType,
            String sourceTitle,
            String sourceResourceId,
            String verificationStatus,
            String sectionOrPage,
            String sanitizedExcerpt,
            double score,
            Instant retrievedAt
    ) {
    }

    record HistoricalKnowledgeResult(
            List<KnowledgeCitationSnapshot> citations,
            List<String> limitations,
            boolean degraded,
            String strategy
    ) {
        public static HistoricalKnowledgeResult empty() {
            return new HistoricalKnowledgeResult(List.of(), List.of(), false, "NONE");
        }
    }
}
