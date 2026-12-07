package com.incidentiq.analysis.infrastructure.ai.test;

import com.incidentiq.analysis.application.context.TokenBudgetManager;
import com.incidentiq.analysis.application.port.out.LlmProviderPort;
import com.incidentiq.analysis.application.result.StructuredAiOutput;
import com.incidentiq.analysis.application.result.StructuredAiOutput.HypothesisDto;
import com.incidentiq.analysis.application.result.StructuredAiOutput.ObservationDto;
import com.incidentiq.analysis.application.result.StructuredAiOutput.RecommendationDto;
import com.incidentiq.analysis.application.result.StructuredAiOutput.RelatedHistoricalIncidentDto;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.incidentiq.analysis.domain.exception.LlmProviderException;
import com.incidentiq.analysis.domain.model.LlmProvider;
import com.incidentiq.analysis.domain.model.UsageSource;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Deterministic LLM provider adapter strictly restricted to the {@code test} Spring profile.
 * Supports controlled fault injection (timeouts, retryable/permanent failures, malformed JSON,
 * ungrounded evidence IDs, insufficient evidence) without network calls or paid API keys.
 */
@Component
@Profile("test")
public class DeterministicTestLlmProviderAdapter implements LlmProviderPort {

    public enum SimulationMode {
        AUTO_FROM_PROMPT,
        VALID_RCA,
        INSUFFICIENT_EVIDENCE,
        MALFORMED_JSON,
        INVALID_EVIDENCE_REF,
        RETRYABLE_FAILURE,
        PERMANENT_FAILURE,
        TIMEOUT
    }

    private final AtomicReference<SimulationMode> forcedMode = new AtomicReference<>(SimulationMode.AUTO_FROM_PROMPT);

    public void setMode(SimulationMode mode) {
        this.forcedMode.set(mode != null ? mode : SimulationMode.AUTO_FROM_PROMPT);
    }

    public void reset() {
        this.forcedMode.set(SimulationMode.AUTO_FROM_PROMPT);
    }

    @Override
    public boolean supports(LlmProvider provider) {
        return provider == LlmProvider.TEST;
    }

    @Override
    public LlmProviderResponse investigate(LlmProviderRequest request) {
        SimulationMode mode = forcedMode.get();
        switch (mode) {
            case RETRYABLE_FAILURE -> throw new LlmProviderException(
                    "PROVIDER_UNAVAILABLE", "Simulated temporary provider outage", true, Duration.ofMillis(100), null
            );
            case PERMANENT_FAILURE -> throw new LlmProviderException(
                    "PROVIDER_AUTH_ERROR", "Simulated permanent credential rejection", false, null, null
            );
            case TIMEOUT -> throw new LlmProviderException(
                    "PROVIDER_TIMEOUT", "Simulated provider timeout", true, null, null
            );
            case MALFORMED_JSON -> {
                return new LlmProviderResponse(
                        "{broken-json-not-valid", null, 120L, 20L, 140L, UsageSource.ESTIMATED, "test-bad-json", 0
                );
            }
            case INVALID_EVIDENCE_REF -> {
                StructuredAiOutput ungrounded = new StructuredAiOutput(
                        "Hallucinated reference test",
                        "HYPOTHESES_AVAILABLE",
                        List.of(new ObservationDto("Observed error", List.of("E999"))),
                        List.of(new HypothesisDto(
                                "H1", "Fabricated hypothesis", "Cites nonexistent E999", "HIGH",
                                List.of("E999"), List.of(), List.of("Check logs"), List.of()
                        )),
                        List.of(),
                        List.of(),
                        List.of()
                );
                return new LlmProviderResponse(null, ungrounded, 150L, 80L, 230L, UsageSource.ESTIMATED, "test-invalid-ref", 0);
            }
            case INSUFFICIENT_EVIDENCE -> {
                return buildInsufficientEvidenceResponse(request);
            }
            default -> {
                return buildFromPrompt(request);
            }
        }
    }

    private LlmProviderResponse buildFromPrompt(LlmProviderRequest request) {
        String lower = request.userPrompt() != null ? request.userPrompt().toLowerCase(Locale.ROOT) : "";
        List<String> validIds = request.registeredEvidenceIds() == null ? List.of() : request.registeredEvidenceIds();
        String e1 = validIds.isEmpty() ? null : validIds.getFirst();
        List<String> primaryCitations = e1 == null ? List.of()
                : (validIds.size() > 1 ? List.of(e1, validIds.get(1)) : List.of(e1));

        long inTok = TokenBudgetManager.estimateTokens(request.systemPrompt())
                + TokenBudgetManager.estimateTokens(request.userPrompt());

        if (forcedMode.get() == SimulationMode.AUTO_FROM_PROMPT
                && (validIds.isEmpty() || lower.contains("generic http 500") || lower.contains("insufficient"))) {
            return buildInsufficientEvidenceResponse(request);
        }

        String title = "Application dependency or resource contention";
        String desc = "Observed evidence indicates elevated runtime failures in the target service.";
        if (lower.contains("hikari") || lower.contains("connection pool") || lower.contains("sql")) {
            title = "Database connection pool exhaustion";
            desc = "Repeated database connection acquisition timeouts indicate pool saturation or unclosed connections.";
        } else if (lower.contains("redis") || lower.contains("jedis") || lower.contains("lettuce")) {
            title = "Redis cache connectivity or timeout";
            desc = "Cache client timeouts indicate Redis latency or network saturation.";
        } else if (lower.contains("outofmemory") || lower.contains("heap")) {
            title = "JVM heap memory exhaustion";
            desc = "OutOfMemoryError observed in runtime logs indicating memory leak or under-provisioned heap.";
        } else if (lower.contains("401") || lower.contains("unauthorized") || lower.contains("jwt") || lower.contains("auth")) {
            title = "Authentication or token validation failure";
            desc = "Elevated authentication failures indicate expired signing keys, clock skew, or invalid client tokens.";
        }

        List<String> ragCitations = new ArrayList<>();
        if (request.userPrompt() != null) {
            Matcher m = Pattern.compile("(?m)^- ([HK]\\d+) \\[").matcher(request.userPrompt());
            while (m.find() && ragCitations.size() < 3) {
                ragCitations.add(m.group(1));
            }
        }
        List<RelatedHistoricalIncidentDto> relatedHistorical = ragCitations.stream()
                .filter(c -> c.startsWith("H"))
                .limit(2)
                .map(c -> new RelatedHistoricalIncidentDto(
                        "HISTORICAL-" + c,
                        "Retrieved historical incident match (" + c + ")",
                        "Retrieved via Phase 09 RAG hybrid similarity for current failure symptoms.",
                        "UNVERIFIED",
                        List.of(c)
                ))
                .toList();

        StructuredAiOutput output = new StructuredAiOutput(
                "Automated investigation identified plausible root cause hypotheses grounded in "
                        + primaryCitations.size() + " registered evidence items"
                        + (ragCitations.isEmpty() ? "." : " and " + ragCitations.size() + " knowledge citations."),
                "HYPOTHESES_AVAILABLE",
                e1 == null ? List.of() : List.of(new ObservationDto(
                        "Failure pattern detected in supplied incident evidence.", primaryCitations
                )),
                List.of(new HypothesisDto(
                        "H1",
                        title,
                        desc,
                        "MEDIUM",
                        primaryCitations,
                        List.of(),
                        List.of("Inspect service dependency pool and latency metrics", "Correlate recent trace IDs"),
                        List.of("No external APM or database telemetry metrics were supplied."),
                        ragCitations
                )),
                List.of(
                        new RecommendationDto(
                                "R1",
                                "HIGH",
                                "DIAGNOSTIC",
                                "Inspect active resource pool utilization and slow query logs",
                                "Confirm whether downstream saturation matches error timestamps",
                                "Read-only observability access",
                                "LOW",
                                false,
                                List.of("H1"),
                                primaryCitations,
                                "Verify pool wait count drops to zero"
                        ),
                        new RecommendationDto(
                                "R2",
                                "MEDIUM",
                                "MITIGATION",
                                "Consider rolling restart of degraded instances only after capturing heap/thread diagnostics",
                                "Temporarily relieve stuck connections pending permanent fix",
                                "Active incident commander approval",
                                "MEDIUM",
                                true,
                                List.of("H1"),
                                primaryCitations,
                                "Monitor error rate for 10 minutes after restart"
                        )
                ),
                List.of("Database server CPU and active connection metrics", "Recent deployment changelog"),
                List.of("Hypotheses are derived strictly from bounded operational evidence and are not yet human-confirmed."),
                relatedHistorical
        );

        long outTok = 240L;
        return new LlmProviderResponse(
                null, output, inTok, outTok, inTok + outTok, UsageSource.ESTIMATED,
                "test-" + UUID.randomUUID(), 0
        );
    }

    private LlmProviderResponse buildInsufficientEvidenceResponse(LlmProviderRequest request) {
        long inTok = TokenBudgetManager.estimateTokens(request.systemPrompt())
                + TokenBudgetManager.estimateTokens(request.userPrompt());
        List<String> validIds = request.registeredEvidenceIds() == null ? List.of() : request.registeredEvidenceIds();
        List<String> obsIds = validIds.isEmpty() ? List.of() : List.of(validIds.getFirst());

        StructuredAiOutput output = new StructuredAiOutput(
                "Available operational evidence is insufficient to establish a reliable root cause hypothesis.",
                "INSUFFICIENT_EVIDENCE",
                obsIds.isEmpty() ? List.of() : List.of(new ObservationDto(
                        "Generic failure signal recorded without stack trace or dependency error details.", obsIds
                )),
                List.of(),
                List.of(new RecommendationDto(
                        "R1",
                        "HIGH",
                        "DIAGNOSTIC",
                        "Enable structured exception logging and collect downstream dependency trace spans",
                        "Obtain actionable diagnostic evidence for follow-up analysis",
                        "Non-intrusive observability check",
                        "LOW",
                        false,
                        List.of(),
                        obsIds,
                        "Re-run manual investigation once diagnostic logs are attached"
                )),
                List.of("Exception stack traces", "Downstream dependency error codes", "Distributed trace spans"),
                List.of("Generic error logs lack specific failure signatures; no root cause hypothesis fabricated.")
        );
        return new LlmProviderResponse(
                null, output, inTok, 130L, inTok + 130L, UsageSource.ESTIMATED,
                "test-insufficient-" + UUID.randomUUID(), 0
        );
    }
}
