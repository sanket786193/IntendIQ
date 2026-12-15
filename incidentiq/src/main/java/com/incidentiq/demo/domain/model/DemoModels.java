package com.incidentiq.demo.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class DemoModels {

    private DemoModels() {
    }

    public record DemoService(
            UUID id,
            String name,
            String slug,
            String environment,
            String technologyStack,
            String status,
            long logCount,
            long errorCount
    ) {
    }

    public record DemoLogEvent(
            UUID id,
            String eventId,
            UUID serviceId,
            String serviceName,
            String environment,
            String level,
            String message,
            String exceptionType,
            String traceId,
            Instant occurredAt,
            Map<String, Object> attributes
    ) {
    }

    public record DemoDetectionRule(
            UUID id,
            String name,
            String ruleType,
            String severity,
            int windowSeconds,
            String expression,
            String status
    ) {
    }

    public record DemoHypothesis(
            String hypothesisId,
            String title,
            String description,
            String confidence,
            List<String> evidenceIds,
            List<String> knowledgeCitations,
            List<String> verificationSteps
    ) {
    }

    public record DemoAnalysisReport(
            UUID analysisId,
            String mode,
            String summary,
            List<DemoHypothesis> hypotheses,
            List<String> missingEvidence,
            List<String> limitations,
            Instant completedAt
    ) {
    }

    public record DemoIncident(
            UUID id,
            String reference,
            UUID serviceId,
            String serviceName,
            String title,
            String severity,
            String status,
            String source,
            String fingerprint,
            Instant createdAt,
            Instant acknowledgedAt,
            Instant resolvedAt,
            String resolutionSummary,
            List<String> timeline,
            DemoAnalysisReport analysis
    ) {
    }

    public record DemoKnowledgeDoc(
            UUID id,
            String title,
            String documentType,
            String category,
            String excerpt,
            double relevanceScore
    ) {
    }

    public record DemoNotification(
            UUID id,
            String eventType,
            String severity,
            String title,
            String summary,
            UUID incidentId,
            boolean externalDeliverySuppressed,
            boolean read,
            Instant createdAt
    ) {
    }

    public record DemoPipelineStep(
            String stage,
            String detail,
            Instant timestamp
    ) {
    }

    public record DemoQuotaState(
            int simulationsUsed,
            int maxSimulations,
            int aiAnalysesUsed,
            int maxAiAnalyses
    ) {
    }

    public record DemoSessionSnapshot(
            UUID sessionId,
            String projectName,
            String tenantTag,
            String mode,
            Instant createdAt,
            Instant expiresAt,
            List<DemoService> services,
            List<DemoLogEvent> logs,
            List<DemoDetectionRule> rules,
            List<DemoIncident> incidents,
            List<DemoKnowledgeDoc> knowledgeDocs,
            List<DemoNotification> notifications,
            List<DemoPipelineStep> lastSimulationTrace,
            DemoQuotaState quota
    ) {
    }
}
