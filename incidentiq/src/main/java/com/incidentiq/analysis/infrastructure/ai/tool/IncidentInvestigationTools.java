package com.incidentiq.analysis.infrastructure.ai.tool;

import com.incidentiq.analysis.application.port.in.IncidentToolQueryUseCase;
import com.incidentiq.analysis.domain.service.ContextSanitizer;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.stereotype.Component;

/**
 * Builds bounded, server-side project- and incident-scoped read-only Spring AI {@link ToolCallback}s.
 * Never accepts arbitrary projectId or incidentId from LLM tool arguments, and strictly caps total calls.
 */
@Component
public class IncidentInvestigationTools {

    private final IncidentToolQueryUseCase toolQueryUseCase;

    public IncidentInvestigationTools(IncidentToolQueryUseCase toolQueryUseCase) {
        this.toolQueryUseCase = toolQueryUseCase;
    }

    public ToolSession createScopedTools(UUID projectId, UUID incidentId, int maxCalls) {
        AtomicInteger callCounter = new AtomicInteger(0);
        int boundedMax = Math.max(0, Math.min(maxCalls, 20));
        List<ToolCallback> callbacks = List.of(
                FunctionToolCallback.<String>builder("getIncidentDetails",
                                (Supplier<String>) () -> guard(callCounter, boundedMax,
                                        () -> toolQueryUseCase.getIncidentDetails(projectId, incidentId)))
                        .description("Get read-only sanitized metadata and summary for the current incident.")
                        .build(),
                FunctionToolCallback.<LimitRequest, List<String>>builder("getIncidentEvidence",
                                req -> guard(callCounter, boundedMax,
                                        () -> toolQueryUseCase.getIncidentEvidence(
                                                projectId, incidentId, req != null && req.limit() != null ? req.limit() : 10)))
                        .description("Get sanitized evidence snapshots attached to the current incident.")
                        .inputType(LimitRequest.class)
                        .build(),
                FunctionToolCallback.<LogSearchRequest, List<String>>builder("searchIncidentLogs",
                                req -> guard(callCounter, boundedMax,
                                        () -> toolQueryUseCase.searchIncidentLogs(
                                                projectId, incidentId,
                                                req != null ? sanitizeArg(req.level()) : null,
                                                req != null ? sanitizeArg(req.keyword()) : null,
                                                req != null ? sanitizeArg(req.traceId()) : null,
                                                req != null && req.limit() != null ? req.limit() : 10)))
                        .description("Search bounded sanitized logs for the current incident service/time window.")
                        .inputType(LogSearchRequest.class)
                        .build(),
                FunctionToolCallback.<String>builder("getDetectionRuleDetails",
                                (Supplier<String>) () -> guard(callCounter, boundedMax,
                                        () -> toolQueryUseCase.getDetectionRuleDetails(projectId, incidentId)))
                        .description("Get read-only detection rule configuration for the current incident.")
                        .build(),
                FunctionToolCallback.<String>builder("getServiceMetadata",
                                (Supplier<String>) () -> guard(callCounter, boundedMax,
                                        () -> toolQueryUseCase.getServiceMetadata(projectId, incidentId)))
                        .description("Get read-only service metadata (technology stack, environment, version).")
                        .build(),
                FunctionToolCallback.<LimitRequest, List<String>>builder("getIncidentTimeline",
                                req -> guard(callCounter, boundedMax,
                                        () -> toolQueryUseCase.getIncidentTimeline(
                                                projectId, incidentId, req != null && req.limit() != null ? req.limit() : 15)))
                        .description("Get chronological read-only timeline events for the current incident.")
                        .inputType(LimitRequest.class)
                        .build()
        );
        return new ToolSession(callbacks, callCounter);
    }

    private <T> T guard(AtomicInteger counter, int maxCalls, Supplier<T> action) {
        if (counter.incrementAndGet() > maxCalls) {
            throw new IllegalStateException("Tool call limit (" + maxCalls + ") exceeded for investigation");
        }
        return action.get();
    }

    private String sanitizeArg(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return ContextSanitizer.sanitizeAndBound(raw, 128);
    }

    public record LimitRequest(Integer limit) {
    }

    public record LogSearchRequest(String level, String keyword, String traceId, Integer limit) {
    }

    public record ToolSession(List<ToolCallback> callbacks, AtomicInteger callCounter) {
        public int callsExecuted() {
            return Math.max(0, callCounter.get());
        }
    }
}
