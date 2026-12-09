package com.incidentiq.analysis.domain.model;

import java.util.List;

public record RootCauseHypothesis(
        String hypothesisId,
        String title,
        String description,
        ConfidenceLevel confidence,
        List<String> supportingEvidenceIds,
        List<String> contradictingEvidenceIds,
        List<String> verificationSteps,
        List<String> limitations,
        List<String> historicalKnowledgeIds
) {
    public RootCauseHypothesis(
            String hypothesisId,
            String title,
            String description,
            ConfidenceLevel confidence,
            List<String> supportingEvidenceIds,
            List<String> contradictingEvidenceIds,
            List<String> verificationSteps,
            List<String> limitations
    ) {
        this(hypothesisId, title, description, confidence, supportingEvidenceIds,
                contradictingEvidenceIds, verificationSteps, limitations, List.of());
    }

    public RootCauseHypothesis {
        supportingEvidenceIds = supportingEvidenceIds == null ? List.of() : List.copyOf(supportingEvidenceIds);
        contradictingEvidenceIds = contradictingEvidenceIds == null ? List.of() : List.copyOf(contradictingEvidenceIds);
        verificationSteps = verificationSteps == null ? List.of() : List.copyOf(verificationSteps);
        limitations = limitations == null ? List.of() : List.copyOf(limitations);
        historicalKnowledgeIds = historicalKnowledgeIds == null ? List.of() : List.copyOf(historicalKnowledgeIds);
    }
}
