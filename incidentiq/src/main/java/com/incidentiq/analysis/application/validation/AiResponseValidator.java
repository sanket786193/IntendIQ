package com.incidentiq.analysis.application.validation;

import com.incidentiq.analysis.application.port.out.AnalysisMetricsPort;
import com.incidentiq.analysis.application.port.out.StructuredOutputCodecPort;
import com.incidentiq.analysis.application.result.StructuredAiOutput;
import com.incidentiq.analysis.application.result.StructuredAiOutput.HypothesisDto;
import com.incidentiq.analysis.application.result.StructuredAiOutput.ObservationDto;
import com.incidentiq.analysis.application.result.StructuredAiOutput.RecommendationDto;
import com.incidentiq.analysis.application.result.StructuredAiOutput.RelatedHistoricalIncidentDto;
import com.incidentiq.analysis.domain.exception.AiResponseValidationException;
import com.incidentiq.analysis.domain.model.AnalysisStatus;
import com.incidentiq.analysis.domain.model.ConfidenceLevel;
import com.incidentiq.analysis.domain.model.InvestigationContext;
import com.incidentiq.analysis.domain.model.InvestigationObservation;
import com.incidentiq.analysis.domain.model.InvestigationResult;
import com.incidentiq.analysis.domain.model.InvestigationResult.RelatedHistoricalIncident;
import com.incidentiq.analysis.domain.model.LlmProvider;
import com.incidentiq.analysis.domain.model.RecommendationCategory;
import com.incidentiq.analysis.domain.model.RecommendationPriority;
import com.incidentiq.analysis.domain.model.RemediationRecommendation;
import com.incidentiq.analysis.domain.model.RiskLevel;
import com.incidentiq.analysis.domain.model.RootCauseHypothesis;
import com.incidentiq.analysis.domain.service.ContextSanitizer;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * 9-stage validation pipeline verifying structured AI output schema, enum bounds,
 * evidence grounding against the exact investigation context registry, hypothesis consistency,
 * advisory safety policies, and credential leakage prevention.
 */
@Component
public class AiResponseValidator {

    private static final int MAX_SUMMARY_LENGTH = 4000;
    private static final int MAX_COLLECTION_SIZE = 20;
    private static final Pattern UNSAFE_EXECUTION_PATTERN = Pattern.compile(
            "(?i)\\b(rm\\s+-rf|kubectl\\s+delete|drop\\s+table|truncate\\s+table|sudo\\s+|curl\\s+.*\\|\\s*sh)\\b"
    );

    private final StructuredOutputCodecPort codec;
    private final AnalysisMetricsPort metrics;

    public AiResponseValidator(StructuredOutputCodecPort codec, AnalysisMetricsPort metrics) {
        this.codec = codec;
        this.metrics = metrics;
    }

    public ValidationOutcome validateAndMap(
            UUID jobId,
            InvestigationContext context,
            StructuredAiOutput preParsed,
            String rawJson,
            LlmProvider provider,
            String modelName,
            String promptVersion,
            Instant now
    ) {
        long startNanos = System.nanoTime();
        List<String> errors = new ArrayList<>();
        int invalidEvidenceCount = 0;

        try {
            // Stage 1: Parse JSON if not already parsed
            StructuredAiOutput dto = preParsed;
            if (dto == null) {
                if (rawJson == null || rawJson.isBlank()) {
                    errors.add("Model response is empty");
                    return fail(errors, 0);
                }
                if (rawJson.length() > 64_000) {
                    errors.add("Model response exceeds 64KB maximum size");
                    return fail(errors, 0);
                }
                try {
                    dto = codec.parse(rawJson);
                } catch (RuntimeException ex) {
                    errors.add("Malformed structured JSON output: " + ex.getMessage());
                    return fail(errors, 0);
                }
            }

            if (dto == null) {
                errors.add("Structured response deserialized to null");
                return fail(errors, 0);
            }

            // Stage 2 & 3: Required fields & collection bounds
            String summary = ContextSanitizer.sanitizeAndBound(dto.summary(), MAX_SUMMARY_LENGTH);
            if (summary == null || summary.isBlank()) {
                errors.add("summary must not be blank");
            }

            AnalysisStatus analysisStatus = null;
            try {
                analysisStatus = AnalysisStatus.fromString(dto.analysisStatus());
            } catch (RuntimeException ex) {
                errors.add("Invalid analysisStatus: " + dto.analysisStatus());
            }

            Set<String> validEvidenceIds = context.registeredEvidenceIds();
            Set<String> validKnowledgeIds = context.registeredKnowledgeCitationIds();
            Set<String> validRecCitations = new java.util.HashSet<>(validEvidenceIds);
            validRecCitations.addAll(validKnowledgeIds);

            // Stage 4-6: Observations + Evidence ID grounding
            List<InvestigationObservation> observations = new ArrayList<>();
            if (dto.observations() != null) {
                if (dto.observations().size() > MAX_COLLECTION_SIZE) {
                    errors.add("observations exceeds maximum size " + MAX_COLLECTION_SIZE);
                } else {
                    for (ObservationDto obs : dto.observations()) {
                        String desc = ContextSanitizer.sanitizeAndBound(obs.description(), 1000);
                        if (desc == null || desc.isBlank()) {
                            errors.add("Observation description must not be blank");
                            continue;
                        }
                        List<String> evIds = obs.evidenceIds() == null ? List.of() : obs.evidenceIds();
                        invalidEvidenceCount += checkEvidenceIds(evIds, validEvidenceIds, errors, "observation");
                        observations.add(new InvestigationObservation(desc, evIds));
                    }
                }
            }

            // Stage 4-7: Hypotheses + supporting evidence requirement
            List<RootCauseHypothesis> hypotheses = new ArrayList<>();
            if (dto.hypotheses() != null) {
                if (dto.hypotheses().size() > MAX_COLLECTION_SIZE) {
                    errors.add("hypotheses exceeds maximum size " + MAX_COLLECTION_SIZE);
                } else {
                    int idx = 1;
                    for (HypothesisDto h : dto.hypotheses()) {
                        String title = ContextSanitizer.sanitizeAndBound(h.title(), 300);
                        String desc = ContextSanitizer.sanitizeAndBound(h.description(), 2000);
                        if (title == null || title.isBlank() || desc == null || desc.isBlank()) {
                            errors.add("Hypothesis title and description must not be blank");
                            continue;
                        }
                        ConfidenceLevel confidence = ConfidenceLevel.LOW;
                        try {
                            confidence = ConfidenceLevel.fromString(h.confidence());
                        } catch (RuntimeException ex) {
                            errors.add("Invalid hypothesis confidence: " + h.confidence());
                        }
                        List<String> supportIds = h.supportingEvidenceIds() == null ? List.of() : h.supportingEvidenceIds();
                        List<String> contraIds = h.contradictingEvidenceIds() == null ? List.of() : h.contradictingEvidenceIds();
                        List<String> histIds = h.historicalKnowledgeIds() == null ? List.of() : h.historicalKnowledgeIds();
                        invalidEvidenceCount += checkEvidenceIds(supportIds, validEvidenceIds, errors, "hypothesis.supportingEvidenceIds");
                        invalidEvidenceCount += checkEvidenceIds(contraIds, validEvidenceIds, errors, "hypothesis.contradictingEvidenceIds");
                        invalidEvidenceCount += checkEvidenceIds(histIds, validKnowledgeIds, errors, "hypothesis.historicalKnowledgeIds");

                        if (analysisStatus == AnalysisStatus.HYPOTHESES_AVAILABLE && supportIds.isEmpty()) {
                            errors.add("Substantive hypothesis '" + title + "' must cite at least one valid supporting evidence ID");
                        }
                        List<String> steps = sanitizeBoundedList(h.verificationSteps(), 10, 400);
                        List<String> hLimits = sanitizeBoundedList(h.limitations(), 10, 400);
                        String hId = (h.hypothesisId() != null && !h.hypothesisId().isBlank())
                                ? ContextSanitizer.sanitizeAndBound(h.hypothesisId(), 50)
                                : "H" + idx;
                        hypotheses.add(new RootCauseHypothesis(
                                hId, title, desc, confidence, supportIds, contraIds, steps, hLimits, histIds
                        ));
                        idx++;
                    }
                }
            }

            if (analysisStatus == AnalysisStatus.HYPOTHESES_AVAILABLE && hypotheses.isEmpty()) {
                errors.add("HYPOTHESES_AVAILABLE requires at least one validated hypothesis");
            }

            // Stage 8: Advisory Recommendation & Risk Policy
            List<RemediationRecommendation> recommendations = new ArrayList<>();
            if (dto.recommendations() != null) {
                if (dto.recommendations().size() > MAX_COLLECTION_SIZE) {
                    errors.add("recommendations exceeds maximum size " + MAX_COLLECTION_SIZE);
                } else {
                    int idx = 1;
                    for (RecommendationDto r : dto.recommendations()) {
                        String action = ContextSanitizer.sanitizeAndBound(r.action(), 1000);
                        if (action == null || action.isBlank()) {
                            errors.add("Recommendation action must not be blank");
                            continue;
                        }
                        if (UNSAFE_EXECUTION_PATTERN.matcher(action).find()) {
                            errors.add("Unsafe destructive command detected in recommendation action");
                            continue;
                        }
                        RecommendationPriority priority = RecommendationPriority.MEDIUM;
                        try {
                            if (r.priority() != null) {
                                priority = RecommendationPriority.fromString(r.priority());
                            }
                        } catch (RuntimeException ex) {
                            errors.add("Invalid recommendation priority: " + r.priority());
                        }
                        RecommendationCategory category = RecommendationCategory.DIAGNOSTIC;
                        try {
                            if (r.category() != null) {
                                category = RecommendationCategory.fromString(r.category());
                            }
                        } catch (RuntimeException ex) {
                            errors.add("Invalid recommendation category: " + r.category());
                        }
                        RiskLevel risk = RiskLevel.LOW;
                        try {
                            if (r.riskLevel() != null) {
                                risk = RiskLevel.fromString(r.riskLevel());
                            }
                        } catch (RuntimeException ex) {
                            errors.add("Invalid recommendation riskLevel: " + r.riskLevel());
                        }

                        List<String> evIds = r.evidenceIds() == null ? List.of() : r.evidenceIds();
                        invalidEvidenceCount += checkEvidenceIds(evIds, validRecCitations, errors, "recommendation.evidenceIds");

                        // Policy: production state changes (MITIGATION, PERMANENT_FIX, or restart/deploy/config) require human approval
                        boolean requiresApproval = Boolean.TRUE.equals(r.requiresHumanApproval())
                                || category == RecommendationCategory.MITIGATION
                                || category == RecommendationCategory.PERMANENT_FIX
                                || mentionsProductionMutation(action);

                        String recId = (r.recommendationId() != null && !r.recommendationId().isBlank())
                                ? ContextSanitizer.sanitizeAndBound(r.recommendationId(), 50)
                                : "R" + idx;
                        recommendations.add(new RemediationRecommendation(
                                recId,
                                priority,
                                category,
                                action,
                                ContextSanitizer.sanitizeAndBound(r.expectedOutcome(), 500),
                                ContextSanitizer.sanitizeAndBound(r.preconditions(), 500),
                                risk,
                                requiresApproval,
                                sanitizeBoundedList(r.relatedHypothesisIds(), 10, 50),
                                evIds,
                                ContextSanitizer.sanitizeAndBound(r.verificationAfterAction(), 500)
                        ));
                        idx++;
                    }
                }
            }

            // Stage 9: Secret Leakage Prevention across entire serialized response
            String serialized = codec.serialize(dto);
            if (ContextSanitizer.containsUnsanitizedSecret(serialized)) {
                errors.add("Potential secret or credential pattern detected in model output");
            }

            List<RelatedHistoricalIncident> relatedHistorical = new ArrayList<>();
            if (dto.relatedHistoricalIncidents() != null) {
                if (dto.relatedHistoricalIncidents().size() > MAX_COLLECTION_SIZE) {
                    errors.add("relatedHistoricalIncidents exceeds maximum size " + MAX_COLLECTION_SIZE);
                } else {
                    for (RelatedHistoricalIncidentDto rel : dto.relatedHistoricalIncidents()) {
                        String ref = ContextSanitizer.sanitizeAndBound(rel.reference(), 100);
                        String title = ContextSanitizer.sanitizeAndBound(rel.title(), 300);
                        if (ref == null || ref.isBlank() || title == null || title.isBlank()) {
                            errors.add("relatedHistoricalIncident reference and title must not be blank");
                            continue;
                        }
                        List<String> cites = rel.citations() == null ? List.of() : rel.citations();
                        invalidEvidenceCount += checkEvidenceIds(cites, validKnowledgeIds, errors, "relatedHistoricalIncident.citations");
                        if (cites.isEmpty()) {
                            errors.add("relatedHistoricalIncident '" + ref + "' must cite at least one valid knowledge citation ID");
                        }
                        relatedHistorical.add(new RelatedHistoricalIncident(
                                ref,
                                title,
                                ContextSanitizer.sanitizeAndBound(rel.relevanceReason(), 500),
                                ContextSanitizer.sanitizeAndBound(rel.rootCauseStatus(), 50),
                                cites
                        ));
                    }
                }
            }

            if (!errors.isEmpty()) {
                return fail(errors, invalidEvidenceCount);
            }

            List<String> missingEvidence = sanitizeBoundedList(dto.missingEvidence(), MAX_COLLECTION_SIZE, 300);
            List<String> limitations = sanitizeBoundedList(dto.limitations(), MAX_COLLECTION_SIZE, 400);

            InvestigationResult result = new InvestigationResult(
                    UUID.randomUUID(),
                    jobId,
                    context.projectId(),
                    context.incidentId(),
                    summary,
                    analysisStatus,
                    observations,
                    hypotheses,
                    recommendations,
                    missingEvidence,
                    limitations,
                    relatedHistorical,
                    provider,
                    modelName,
                    promptVersion,
                    context.contextHash(),
                    context.truncated(),
                    now
            );
            return new ValidationOutcome(true, result, List.of());
        } finally {
            metrics.recordResponseValidationDuration(Duration.ofNanos(System.nanoTime() - startNanos));
        }
    }

    private int checkEvidenceIds(
            List<String> citedIds,
            Set<String> validEvidenceIds,
            List<String> errors,
            String fieldName
    ) {
        int invalid = 0;
        for (String id : citedIds) {
            if (id == null || !validEvidenceIds.contains(id)) {
                errors.add("Unknown or ungrounded evidence reference '" + id + "' in " + fieldName);
                invalid++;
            }
        }
        return invalid;
    }

    private boolean mentionsProductionMutation(String action) {
        String lower = action.toLowerCase(Locale.ROOT);
        return lower.contains("restart")
                || lower.contains("deploy")
                || lower.contains("rollback")
                || lower.contains("config")
                || lower.contains("scale");
    }

    private List<String> sanitizeBoundedList(List<String> raw, int maxItems, int maxLen) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        return raw.stream()
                .filter(s -> s != null && !s.isBlank())
                .limit(maxItems)
                .map(s -> ContextSanitizer.sanitizeAndBound(s, maxLen))
                .toList();
    }

    private ValidationOutcome fail(List<String> errors, int invalidEvidenceCount) {
        metrics.recordResponseInvalid();
        if (invalidEvidenceCount > 0) {
            metrics.recordInvalidEvidenceReferences(invalidEvidenceCount);
        }
        return new ValidationOutcome(false, null, List.copyOf(errors));
    }

    public record ValidationOutcome(
            boolean valid,
            InvestigationResult result,
            List<String> errors
    ) {
        public AiResponseValidationException toException() {
            return new AiResponseValidationException("INVALID_AI_RESPONSE", String.join("; ", errors));
        }
    }
}
