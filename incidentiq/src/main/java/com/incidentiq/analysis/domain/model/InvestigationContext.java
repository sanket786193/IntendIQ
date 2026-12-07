package com.incidentiq.analysis.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Bounded, sanitized investigation context snapshot assembled prior to LLM invocation.
 * Strictly separates verified observations, unverified human notes, and Phase 09 historical knowledge.
 */
public record InvestigationContext(
        UUID jobId,
        UUID projectId,
        UUID incidentId,
        String incidentReference,
        String title,
        String description,
        String status,
        String severity,
        String source,
        UUID serviceId,
        String serviceName,
        String environment,
        String technologyStack,
        String serviceVersion,
        Instant firstObservedAt,
        Instant createdAt,
        DetectionSnapshot detection,
        List<CompressedLogGroup> logGroups,
        List<EvidenceReference> evidenceRegistry,
        List<TimelineFact> timelineFacts,
        List<HumanNote> humanNotes,
        String humanInvestigationSummary,
        String humanSuspectedCause,
        List<HistoricalResolutionFact> historicalResolutions,
        List<KnowledgeCitationFact> knowledgeCitations,
        List<String> historicalKnowledgeLimitations,
        String contextHash,
        boolean truncated,
        int omittedEventCount,
        int estimatedInputTokens
) {
    public InvestigationContext(
            UUID jobId,
            UUID projectId,
            UUID incidentId,
            String incidentReference,
            String title,
            String description,
            String status,
            String severity,
            String source,
            UUID serviceId,
            String serviceName,
            String environment,
            String technologyStack,
            String serviceVersion,
            Instant firstObservedAt,
            Instant createdAt,
            DetectionSnapshot detection,
            List<CompressedLogGroup> logGroups,
            List<EvidenceReference> evidenceRegistry,
            List<TimelineFact> timelineFacts,
            List<HumanNote> humanNotes,
            String humanInvestigationSummary,
            String humanSuspectedCause,
            List<HistoricalResolutionFact> historicalResolutions,
            String contextHash,
            boolean truncated,
            int omittedEventCount,
            int estimatedInputTokens
    ) {
        this(
                jobId, projectId, incidentId, incidentReference, title, description, status, severity,
                source, serviceId, serviceName, environment, technologyStack, serviceVersion,
                firstObservedAt, createdAt, detection, logGroups, evidenceRegistry, timelineFacts,
                humanNotes, humanInvestigationSummary, humanSuspectedCause, historicalResolutions,
                List.of(), List.of(), contextHash, truncated, omittedEventCount, estimatedInputTokens
        );
    }

    public InvestigationContext {
        knowledgeCitations = knowledgeCitations == null ? List.of() : List.copyOf(knowledgeCitations);
        historicalKnowledgeLimitations = historicalKnowledgeLimitations == null
                ? List.of() : List.copyOf(historicalKnowledgeLimitations);
    }

    public Set<String> registeredEvidenceIds() {
        return evidenceRegistry.stream()
                .map(EvidenceReference::evidenceIdentifier)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    public Set<String> registeredKnowledgeCitationIds() {
        return knowledgeCitations.stream()
                .map(KnowledgeCitationFact::citationId)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    public record DetectionSnapshot(
            UUID candidateId,
            UUID episodeId,
            UUID ruleId,
            String ruleName,
            String ruleType,
            String fingerprint,
            String detectionReason,
            Double observedValue,
            Double threshold,
            Integer windowSeconds,
            Instant recoveredAt,
            String recoveryReason
    ) {
    }

    public record CompressedLogGroup(
            String level,
            String exceptionType,
            String normalizedMessage,
            int occurrences,
            Instant firstObserved,
            Instant lastObserved,
            List<String> representativeEvidenceIds,
            String topStackFrame,
            String sampleTraceId
    ) {
    }

    public record TimelineFact(
            String eventType,
            String summary,
            Instant occurredAt
    ) {
    }

    public record HumanNote(
            String commentType,
            String sanitizedContent,
            Instant createdAt
    ) {
    }

    public record HistoricalResolutionFact(
            String summary,
            String rootCause,
            String rootCauseStatus,
            String remediationActions,
            Instant resolvedAt
    ) {
    }

    public record KnowledgeCitationFact(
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
}
