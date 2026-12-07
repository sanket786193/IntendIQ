package com.incidentiq.analysis.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record InvestigationResult(
        UUID id,
        UUID jobId,
        UUID projectId,
        UUID incidentId,
        String summary,
        AnalysisStatus analysisStatus,
        List<InvestigationObservation> observations,
        List<RootCauseHypothesis> hypotheses,
        List<RemediationRecommendation> recommendations,
        List<String> missingEvidence,
        List<String> limitations,
        List<RelatedHistoricalIncident> relatedHistoricalIncidents,
        LlmProvider provider,
        String modelName,
        String promptVersion,
        String contextHash,
        boolean contextTruncated,
        Instant createdAt
) {
    public InvestigationResult(
            UUID id,
            UUID jobId,
            UUID projectId,
            UUID incidentId,
            String summary,
            AnalysisStatus analysisStatus,
            List<InvestigationObservation> observations,
            List<RootCauseHypothesis> hypotheses,
            List<RemediationRecommendation> recommendations,
            List<String> missingEvidence,
            List<String> limitations,
            LlmProvider provider,
            String modelName,
            String promptVersion,
            String contextHash,
            boolean contextTruncated,
            Instant createdAt
    ) {
        this(id, jobId, projectId, incidentId, summary, analysisStatus, observations, hypotheses,
                recommendations, missingEvidence, limitations, List.of(), provider, modelName,
                promptVersion, contextHash, contextTruncated, createdAt);
    }

    public InvestigationResult {
        observations = observations == null ? List.of() : List.copyOf(observations);
        hypotheses = hypotheses == null ? List.of() : List.copyOf(hypotheses);
        recommendations = recommendations == null ? List.of() : List.copyOf(recommendations);
        missingEvidence = missingEvidence == null ? List.of() : List.copyOf(missingEvidence);
        limitations = limitations == null ? List.of() : List.copyOf(limitations);
        relatedHistoricalIncidents = relatedHistoricalIncidents == null
                ? List.of() : List.copyOf(relatedHistoricalIncidents);
    }

    public record RelatedHistoricalIncident(
            String reference,
            String title,
            String relevanceReason,
            String rootCauseStatus,
            List<String> citations
    ) {
        public RelatedHistoricalIncident {
            citations = citations == null ? List.of() : List.copyOf(citations);
        }
    }
}
