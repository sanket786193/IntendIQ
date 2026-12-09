package com.incidentiq.analysis.application.result;

import java.util.List;

/**
 * Typed structured output contract mapped from Spring AI BeanOutputConverter or raw JSON
 * before layered validation into {@link com.incidentiq.analysis.domain.model.InvestigationResult}.
 */
public record StructuredAiOutput(
        String summary,
        String analysisStatus,
        List<ObservationDto> observations,
        List<HypothesisDto> hypotheses,
        List<RecommendationDto> recommendations,
        List<String> missingEvidence,
        List<String> limitations,
        List<RelatedHistoricalIncidentDto> relatedHistoricalIncidents
) {
    public StructuredAiOutput(
            String summary,
            String analysisStatus,
            List<ObservationDto> observations,
            List<HypothesisDto> hypotheses,
            List<RecommendationDto> recommendations,
            List<String> missingEvidence,
            List<String> limitations
    ) {
        this(summary, analysisStatus, observations, hypotheses, recommendations, missingEvidence, limitations, List.of());
    }

    public record ObservationDto(
            String description,
            List<String> evidenceIds
    ) {
    }

    public record HypothesisDto(
            String hypothesisId,
            String title,
            String description,
            String confidence,
            List<String> supportingEvidenceIds,
            List<String> contradictingEvidenceIds,
            List<String> verificationSteps,
            List<String> limitations,
            List<String> historicalKnowledgeIds
    ) {
        public HypothesisDto(
                String hypothesisId,
                String title,
                String description,
                String confidence,
                List<String> supportingEvidenceIds,
                List<String> contradictingEvidenceIds,
                List<String> verificationSteps,
                List<String> limitations
        ) {
            this(hypothesisId, title, description, confidence, supportingEvidenceIds,
                    contradictingEvidenceIds, verificationSteps, limitations, List.of());
        }
    }

    public record RecommendationDto(
            String recommendationId,
            String priority,
            String category,
            String action,
            String expectedOutcome,
            String preconditions,
            String riskLevel,
            Boolean requiresHumanApproval,
            List<String> relatedHypothesisIds,
            List<String> evidenceIds,
            String verificationAfterAction
    ) {
    }

    public record RelatedHistoricalIncidentDto(
            String reference,
            String title,
            String relevanceReason,
            String rootCauseStatus,
            List<String> citations
    ) {
    }
}
