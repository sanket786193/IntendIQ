package com.incidentiq.analysis.domain.model;

import java.util.List;

public record RemediationRecommendation(
        String recommendationId,
        RecommendationPriority priority,
        RecommendationCategory category,
        String action,
        String expectedOutcome,
        String preconditions,
        RiskLevel riskLevel,
        boolean requiresHumanApproval,
        List<String> relatedHypothesisIds,
        List<String> evidenceIds,
        String verificationAfterAction
) {
    public RemediationRecommendation {
        relatedHypothesisIds = relatedHypothesisIds == null ? List.of() : List.copyOf(relatedHypothesisIds);
        evidenceIds = evidenceIds == null ? List.of() : List.copyOf(evidenceIds);
    }
}
