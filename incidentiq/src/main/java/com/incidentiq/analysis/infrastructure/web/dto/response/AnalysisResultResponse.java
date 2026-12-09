package com.incidentiq.analysis.infrastructure.web.dto.response;

import com.incidentiq.analysis.domain.model.InvestigationObservation;
import com.incidentiq.analysis.domain.model.InvestigationResult;
import com.incidentiq.analysis.domain.model.InvestigationResult.RelatedHistoricalIncident;
import com.incidentiq.analysis.domain.model.RemediationRecommendation;
import com.incidentiq.analysis.domain.model.RootCauseHypothesis;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AnalysisResultResponse(
        UUID analysisId,
        UUID jobId,
        UUID incidentId,
        String status,
        String analysisStatus,
        String provider,
        String model,
        String promptVersion,
        String contextHash,
        boolean contextTruncated,
        String summary,
        List<ObservationItem> observations,
        List<HypothesisItem> hypotheses,
        List<RecommendationItem> recommendations,
        List<String> missingEvidence,
        List<String> limitations,
        List<RelatedHistoricalItem> relatedHistoricalIncidents,
        Instant createdAt
) {
    public static AnalysisResultResponse from(InvestigationResult r) {
        return new AnalysisResultResponse(
                r.id(),
                r.jobId(),
                r.incidentId(),
                "COMPLETED",
                r.analysisStatus().name(),
                r.provider().name(),
                r.modelName(),
                r.promptVersion(),
                r.contextHash(),
                r.contextTruncated(),
                r.summary(),
                r.observations().stream().map(ObservationItem::from).toList(),
                r.hypotheses().stream().map(HypothesisItem::from).toList(),
                r.recommendations().stream().map(RecommendationItem::from).toList(),
                r.missingEvidence(),
                r.limitations(),
                r.relatedHistoricalIncidents().stream().map(RelatedHistoricalItem::from).toList(),
                r.createdAt()
        );
    }

    public record RelatedHistoricalItem(
            String reference,
            String title,
            String relevanceReason,
            String rootCauseStatus,
            List<String> citations
    ) {
        public static RelatedHistoricalItem from(RelatedHistoricalIncident rel) {
            return new RelatedHistoricalItem(
                    rel.reference(), rel.title(), rel.relevanceReason(), rel.rootCauseStatus(), rel.citations()
            );
        }
    }

    public record ObservationItem(String description, List<String> evidenceIds) {
        public static ObservationItem from(InvestigationObservation o) {
            return new ObservationItem(o.description(), o.evidenceIds());
        }
    }

    public record HypothesisItem(
            String hypothesisId,
            String title,
            String description,
            String confidence,
            List<String> evidenceIds,
            List<String> contradictingEvidenceIds,
            List<String> historicalKnowledgeIds,
            List<String> verificationSteps,
            List<String> limitations
    ) {
        public static HypothesisItem from(RootCauseHypothesis h) {
            return new HypothesisItem(
                    h.hypothesisId(),
                    h.title(),
                    h.description(),
                    h.confidence().name(),
                    h.supportingEvidenceIds(),
                    h.contradictingEvidenceIds(),
                    h.historicalKnowledgeIds(),
                    h.verificationSteps(),
                    h.limitations()
            );
        }
    }

    public record RecommendationItem(
            String recommendationId,
            String priority,
            String category,
            String action,
            String expectedOutcome,
            String preconditions,
            String riskLevel,
            boolean requiresHumanApproval,
            List<String> relatedHypothesisIds,
            List<String> evidenceIds,
            String verificationAfterAction
    ) {
        public static RecommendationItem from(RemediationRecommendation rec) {
            return new RecommendationItem(
                    rec.recommendationId(),
                    rec.priority().name(),
                    rec.category().name(),
                    rec.action(),
                    rec.expectedOutcome(),
                    rec.preconditions(),
                    rec.riskLevel().name(),
                    rec.requiresHumanApproval(),
                    rec.relatedHypothesisIds(),
                    rec.evidenceIds(),
                    rec.verificationAfterAction()
            );
        }
    }
}
