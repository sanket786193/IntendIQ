package com.incidentiq.demo.application.usecase;

import com.incidentiq.demo.application.port.in.DemoSessionUseCase;
import com.incidentiq.demo.application.port.out.DemoConfigPort;
import com.incidentiq.demo.application.port.out.DemoRateLimiterPort;
import com.incidentiq.demo.application.port.out.DemoSessionRepositoryPort;
import com.incidentiq.demo.application.port.out.DemoSessionRepositoryPort.StoredDemoSession;
import com.incidentiq.demo.domain.model.DemoModels.DemoAnalysisReport;
import com.incidentiq.demo.domain.model.DemoModels.DemoDetectionRule;
import com.incidentiq.demo.domain.model.DemoModels.DemoHypothesis;
import com.incidentiq.demo.domain.model.DemoModels.DemoIncident;
import com.incidentiq.demo.domain.model.DemoModels.DemoKnowledgeDoc;
import com.incidentiq.demo.domain.model.DemoModels.DemoLogEvent;
import com.incidentiq.demo.domain.model.DemoModels.DemoNotification;
import com.incidentiq.demo.domain.model.DemoModels.DemoPipelineStep;
import com.incidentiq.demo.domain.model.DemoModels.DemoQuotaState;
import com.incidentiq.demo.domain.model.DemoModels.DemoService;
import com.incidentiq.demo.domain.model.DemoModels.DemoSessionSnapshot;
import com.incidentiq.demo.domain.model.DemoScenarioType;
import com.incidentiq.demo.domain.model.DemoWorkspaceException;
import com.incidentiq.demo.domain.model.DemoWorkspaceException.Reason;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class DemoWorkspaceService implements DemoSessionUseCase {

    public static final String DEMO_MODE_LABEL = "DETERMINISTIC_DEMONSTRATION";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final DemoSessionRepositoryPort repository;
    private final DemoRateLimiterPort rateLimiter;
    private final DemoConfigPort config;
    private final Clock clock;

    public DemoWorkspaceService(
            DemoSessionRepositoryPort repository,
            DemoRateLimiterPort rateLimiter,
            DemoConfigPort config,
            Clock clock
    ) {
        this.repository = repository;
        this.rateLimiter = rateLimiter;
        this.config = config;
        this.clock = clock;
    }

    @Override
    public CreatedDemoSession createSession(String clientKey) {
        requireEnabled();
        rateLimiter.checkSessionCreationAllowed(normalizeClient(clientKey), config.sessionsPerHourPerIp());

        Instant now = Instant.now(clock);
        UUID sessionId = UUID.randomUUID();
        String rawToken = generateToken();
        String tokenHash = sha256Hex(rawToken);
        Instant expiresAt = now.plus(config.sessionTtl());

        DemoSessionSnapshot initial = seedCommercePlatform(sessionId, now, expiresAt);
        repository.save(sessionId, tokenHash, initial, config.maxActiveSessions(), now);
        return new CreatedDemoSession(rawToken, initial);
    }

    @Override
    public DemoSessionSnapshot getSnapshot(UUID sessionId, String demoToken) {
        return loadAuthorized(sessionId, demoToken).snapshot();
    }

    @Override
    public DemoSessionSnapshot simulateScenario(
            UUID sessionId,
            String demoToken,
            DemoScenarioType scenario,
            String clientKey
    ) {
        DemoSessionSnapshot current = loadAuthorized(sessionId, demoToken).snapshot();
        if (current.quota().simulationsUsed() >= current.quota().maxSimulations()) {
            throw new DemoWorkspaceException(
                    "Demo session simulation quota reached (" + current.quota().maxSimulations() + " runs max)",
                    Reason.QUOTA_EXCEEDED,
                    60
            );
        }
        rateLimiter.checkSimulationAllowed(sessionId + ":" + normalizeClient(clientKey), config.simulationsPerMinute());

        Instant now = Instant.now(clock);
        DemoService targetService = current.services().stream()
                .filter(s -> s.name().equals(scenario.targetServiceName()))
                .findFirst()
                .orElse(current.services().getFirst());

        List<DemoLogEvent> generatedLogs = new ArrayList<>();
        String batchTag = Long.toString(now.toEpochMilli(), 36);
        int burstCount = scenario == DemoScenarioType.CRITICAL_FATAL_FAILURE ? 3 : 5;
        String baseLevel = scenario == DemoScenarioType.CRITICAL_FATAL_FAILURE ? "FATAL" : "ERROR";

        for (int i = 1; i <= burstCount; i++) {
            String lvl = (i == burstCount && scenario == DemoScenarioType.DB_EXHAUSTION) ? "FATAL" : baseLevel;
            generatedLogs.add(new DemoLogEvent(
                    UUID.randomUUID(),
                    "demo-" + batchTag + "-" + i,
                    targetService.id(),
                    targetService.name(),
                    targetService.environment(),
                    lvl,
                    scenario.logMessage(),
                    scenario.exceptionType(),
                    "tr-demo-" + batchTag + "-" + i,
                    now.minusSeconds(burstCount - i),
                    Map.of(
                            "httpStatus", scenario.httpStatus(),
                            "latencyMs", scenario.latencyMs(),
                            "syntheticDemo", true
                    )
            ));
        }

        List<DemoLogEvent> updatedLogs = new ArrayList<>(generatedLogs);
        updatedLogs.addAll(current.logs());
        if (updatedLogs.size() > 80) {
            updatedLogs = updatedLogs.subList(0, 80);
        }

        List<DemoService> updatedServices = current.services().stream()
                .map(s -> s.id().equals(targetService.id())
                        ? new DemoService(
                                s.id(), s.name(), s.slug(), s.environment(), s.technologyStack(), s.status(),
                                s.logCount() + burstCount, s.errorCount() + burstCount)
                        : s)
                .toList();

        int nextIncNum = current.incidents().size() + 1;
        String incRef = String.format("DEMO-%04d", nextIncNum);
        UUID incidentId = UUID.randomUUID();
        String fingerprint = sha256Hex(targetService.slug() + ":" + scenario.name()).substring(0, 16);

        DemoIncident createdIncident = new DemoIncident(
                incidentId,
                incRef,
                targetService.id(),
                targetService.name(),
                "[Synthetic] " + scenario.title(),
                scenario.severity(),
                "OPEN",
                "DETECTION",
                fingerprint,
                now,
                null,
                null,
                null,
                List.of(
                        now + " • INCIDENT_CREATED — Automatic detection rule matched (" + scenario.ruleExpression() + ")",
                        now + " • EVIDENCE_LINKED — Linked " + burstCount + " synthetic log events (fingerprint=" + fingerprint + ")"
                ),
                null
        );

        List<DemoIncident> updatedIncidents = new ArrayList<>();
        updatedIncidents.add(createdIncident);
        updatedIncidents.addAll(current.incidents());

        DemoNotification notif = new DemoNotification(
                UUID.randomUUID(),
                "INCIDENT_CREATED",
                scenario.severity(),
                "New " + scenario.severity() + " demo incident " + incRef,
                targetService.name() + ": " + scenario.title() + " (external SMTP/Slack delivery suppressed in demo sandbox)",
                incidentId,
                true,
                false,
                now
        );
        List<DemoNotification> updatedNotifs = new ArrayList<>();
        updatedNotifs.add(notif);
        updatedNotifs.addAll(current.notifications());

        List<DemoPipelineStep> trace = List.of(
                new DemoPipelineStep("1. Synthetic Log Generator", "Generated " + burstCount + " structured events for " + targetService.name(), now),
                new DemoPipelineStep("2. API-Key Auth & Normalization", "Validated demo session scope; normalized severity and scrubbed secrets", now),
                new DemoPipelineStep("3. Outbox Persistence (Demo TX)", "Committed logs + event envelope idempotently (tenant=" + current.tenantTag() + ")", now),
                new DemoPipelineStep("4. Kafka Partition Dispatch", "Published LOG_INGESTED envelope keyed by serviceId", now),
                new DemoPipelineStep("5. Sliding-Window Evaluation", "Rule triggered: " + scenario.ruleExpression() + " (fingerprint=" + fingerprint + ")", now),
                new DemoPipelineStep("6. Incident Created (" + incRef + ")", "Opened " + scenario.severity() + " incident cleanly without duplicates", now),
                new DemoPipelineStep("7. Notification Routed (Safe)", "Added in-app demo alert; suppressed external email/webhook calls", now)
        );

        DemoSessionSnapshot next = new DemoSessionSnapshot(
                current.sessionId(),
                current.projectName(),
                current.tenantTag(),
                DEMO_MODE_LABEL,
                current.createdAt(),
                current.expiresAt(),
                updatedServices,
                updatedLogs,
                current.rules(),
                updatedIncidents,
                current.knowledgeDocs(),
                updatedNotifs,
                trace,
                new DemoQuotaState(
                        current.quota().simulationsUsed() + 1,
                        current.quota().maxSimulations(),
                        current.quota().aiAnalysesUsed(),
                        current.quota().maxAiAnalyses()
                )
        );
        repository.updateSnapshot(sessionId, next);
        return next;
    }

    @Override
    public DemoSessionSnapshot triggerDeterministicAnalysis(UUID sessionId, String demoToken, UUID incidentId) {
        DemoSessionSnapshot current = loadAuthorized(sessionId, demoToken).snapshot();
        if (current.quota().aiAnalysesUsed() >= current.quota().maxAiAnalyses()) {
            throw new DemoWorkspaceException(
                    "Demo session AI investigation quota reached (" + current.quota().maxAiAnalyses() + " analyses max)",
                    Reason.QUOTA_EXCEEDED,
                    60
            );
        }

        DemoIncident target = current.incidents().stream()
                .filter(i -> i.id().equals(incidentId))
                .findFirst()
                .orElseThrow(() -> new DemoWorkspaceException("Demo incident not found", Reason.NOT_FOUND));

        Instant now = Instant.now(clock);
        DemoKnowledgeDoc topDoc = current.knowledgeDocs().getFirst();
        DemoAnalysisReport report = new DemoAnalysisReport(
                UUID.randomUUID(),
                DEMO_MODE_LABEL,
                "Deterministic demonstration analysis (not live OpenAI/Ollama output) for "
                        + target.reference() + ": Correlated " + target.serviceName()
                        + " error burst with historical Commerce Platform runbook patterns.",
                List.of(new DemoHypothesis(
                        "H1",
                        "Resource saturation or dependency timeout on " + target.serviceName(),
                        "Recent ERROR/FATAL telemetry matches detection fingerprint " + target.fingerprint()
                                + " and aligns with documented runbook recovery procedures.",
                        "HIGH",
                        List.of("E1", "E2"),
                        List.of(topDoc.title()),
                        List.of(
                                "Inspect active connection pool and downstream latency distribution for " + target.serviceName(),
                                "Verify circuit breaker and cache fallback metrics before scaling instances"
                        )
                )),
                List.of("Live OpenAI/Ollama provider output omitted in offline deterministic demo mode"),
                List.of("Simulated telemetry only; generated deterministically under strict session AI quota"),
                now
        );

        List<DemoIncident> updatedIncidents = current.incidents().stream()
                .map(i -> {
                    if (!i.id().equals(incidentId)) return i;
                    List<String> nextTimeline = new ArrayList<>(i.timeline());
                    nextTimeline.add(now + " • ANALYSIS_COMPLETED — Deterministic demo RCA generated (2 grounded evidence refs)");
                    return new DemoIncident(
                            i.id(), i.reference(), i.serviceId(), i.serviceName(), i.title(),
                            i.severity(), i.status(), i.source(), i.fingerprint(), i.createdAt(),
                            i.acknowledgedAt(), i.resolvedAt(), i.resolutionSummary(), nextTimeline, report
                    );
                })
                .toList();

        DemoSessionSnapshot next = new DemoSessionSnapshot(
                current.sessionId(),
                current.projectName(),
                current.tenantTag(),
                DEMO_MODE_LABEL,
                current.createdAt(),
                current.expiresAt(),
                current.services(),
                current.logs(),
                current.rules(),
                updatedIncidents,
                current.knowledgeDocs(),
                current.notifications(),
                current.lastSimulationTrace(),
                new DemoQuotaState(
                        current.quota().simulationsUsed(),
                        current.quota().maxSimulations(),
                        current.quota().aiAnalysesUsed() + 1,
                        current.quota().maxAiAnalyses()
                )
        );
        repository.updateSnapshot(sessionId, next);
        return next;
    }

    @Override
    public DemoSessionSnapshot transitionIncident(
            UUID sessionId,
            String demoToken,
            UUID incidentId,
            String action,
            String summary
    ) {
        DemoSessionSnapshot current = loadAuthorized(sessionId, demoToken).snapshot();
        Instant now = Instant.now(clock);
        String normAction = action == null ? "" : action.trim().toUpperCase(Locale.ROOT);
        boolean found = false;

        List<DemoIncident> updated = new ArrayList<>();
        for (DemoIncident i : current.incidents()) {
            if (!i.id().equals(incidentId)) {
                updated.add(i);
                continue;
            }
            found = true;
            String nextStatus = switch (normAction) {
                case "ACKNOWLEDGE" -> "ACKNOWLEDGED";
                case "INVESTIGATE" -> "INVESTIGATING";
                case "MITIGATE" -> "MITIGATED";
                case "RESOLVE" -> "RESOLVED";
                default -> throw new DemoWorkspaceException("Unsupported demo transition: " + action, Reason.VALIDATION);
            };
            Instant ackAt = "ACKNOWLEDGE".equals(normAction) || i.acknowledgedAt() == null && !"OPEN".equals(nextStatus)
                    ? (i.acknowledgedAt() != null ? i.acknowledgedAt() : now)
                    : i.acknowledgedAt();
            Instant resAt = "RESOLVED".equals(nextStatus) ? now : i.resolvedAt();
            String resSummary = "RESOLVED".equals(nextStatus)
                    ? (summary != null && !summary.isBlank() ? summary.trim() : "Resolved in demo walkthrough")
                    : i.resolutionSummary();
            List<String> nextTimeline = new ArrayList<>(i.timeline());
            nextTimeline.add(now + " • STATUS_" + nextStatus + " — Demo responder action (" + normAction + ")");

            updated.add(new DemoIncident(
                    i.id(), i.reference(), i.serviceId(), i.serviceName(), i.title(),
                    i.severity(), nextStatus, i.source(), i.fingerprint(), i.createdAt(),
                    ackAt, resAt, resSummary, nextTimeline, i.analysis()
            ));
        }
        if (!found) {
            throw new DemoWorkspaceException("Demo incident not found", Reason.NOT_FOUND);
        }

        DemoSessionSnapshot next = new DemoSessionSnapshot(
                current.sessionId(), current.projectName(), current.tenantTag(), DEMO_MODE_LABEL,
                current.createdAt(), current.expiresAt(), current.services(), current.logs(),
                current.rules(), updated, current.knowledgeDocs(), current.notifications(),
                current.lastSimulationTrace(), current.quota()
        );
        repository.updateSnapshot(sessionId, next);
        return next;
    }

    @Override
    public List<DemoKnowledgeDoc> searchKnowledge(UUID sessionId, String demoToken, String query) {
        DemoSessionSnapshot current = loadAuthorized(sessionId, demoToken).snapshot();
        if (query == null || query.isBlank()) {
            return current.knowledgeDocs();
        }
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<DemoKnowledgeDoc> matches = current.knowledgeDocs().stream()
                .filter(d -> d.title().toLowerCase(Locale.ROOT).contains(q)
                        || d.excerpt().toLowerCase(Locale.ROOT).contains(q)
                        || d.category().toLowerCase(Locale.ROOT).contains(q))
                .toList();
        return matches.isEmpty() ? current.knowledgeDocs() : matches;
    }

    @Override
    public void deleteSession(UUID sessionId, String demoToken) {
        loadAuthorized(sessionId, demoToken);
        repository.deleteById(sessionId);
    }

    @Override
    public int purgeExpiredSessions() {
        return repository.purgeExpired(Instant.now(clock));
    }

    private StoredDemoSession loadAuthorized(UUID sessionId, String demoToken) {
        requireEnabled();
        if (sessionId == null || demoToken == null || demoToken.isBlank()) {
            throw new DemoWorkspaceException("Demo session token is required", Reason.FORBIDDEN);
        }
        StoredDemoSession stored = repository.findById(sessionId)
                .orElseThrow(() -> new DemoWorkspaceException("Demo session not found or expired", Reason.NOT_FOUND));
        Instant now = Instant.now(clock);
        if (!stored.snapshot().expiresAt().isAfter(now)) {
            repository.deleteById(sessionId);
            throw new DemoWorkspaceException("Demo session has expired; create a fresh demo workspace", Reason.EXPIRED);
        }
        if (!MessageDigest.isEqual(
                stored.tokenHash().getBytes(StandardCharsets.UTF_8),
                sha256Hex(demoToken.trim()).getBytes(StandardCharsets.UTF_8))) {
            throw new DemoWorkspaceException("Invalid demo session token", Reason.FORBIDDEN);
        }
        return stored;
    }

    private void requireEnabled() {
        if (!config.isEnabled()) {
            throw new DemoWorkspaceException("Interactive demo sandbox is disabled", Reason.NOT_FOUND);
        }
    }

    private DemoSessionSnapshot seedCommercePlatform(UUID sessionId, Instant now, Instant expiresAt) {
        UUID payId = UUID.randomUUID();
        UUID ordId = UUID.randomUUID();
        UUID invId = UUID.randomUUID();
        UUID authId = UUID.randomUUID();
        UUID notifId = UUID.randomUUID();

        List<DemoService> services = List.of(
                new DemoService(payId, "Payment Service", "payment-service", "PRODUCTION", "Java 21 / Spring Boot / PostgreSQL", "ACTIVE", 1840, 2),
                new DemoService(ordId, "Order Service", "order-service", "PRODUCTION", "Java 21 / Spring Boot / Kafka", "ACTIVE", 2410, 1),
                new DemoService(invId, "Inventory Service", "inventory-service", "PRODUCTION", "Java 21 / Spring Boot / Redis", "ACTIVE", 1320, 0),
                new DemoService(authId, "Authentication Service", "authentication-service", "PRODUCTION", "Java 21 / Spring Security / RS256", "ACTIVE", 980, 0),
                new DemoService(notifId, "Notification Service", "notification-service", "PRODUCTION", "Java 21 / SMTP / Webhook", "ACTIVE", 615, 0)
        );

        List<DemoLogEvent> logs = List.of(
                new DemoLogEvent(UUID.randomUUID(), "demo-seed-1", payId, "Payment Service", "PRODUCTION", "INFO",
                        "Payment settled via stripe gateway in 64ms", null, "tr-seed-101", now.minusSeconds(120),
                        Map.of("httpStatus", 200, "latencyMs", 64, "syntheticDemo", true)),
                new DemoLogEvent(UUID.randomUUID(), "demo-seed-2", ordId, "Order Service", "PRODUCTION", "INFO",
                        "Checkout order ORD-88412 published to Kafka outbox", null, "tr-seed-102", now.minusSeconds(95),
                        Map.of("httpStatus", 200, "latencyMs", 38, "syntheticDemo", true)),
                new DemoLogEvent(UUID.randomUUID(), "demo-seed-3", invId, "Inventory Service", "PRODUCTION", "WARN",
                        "Redis cache lookup slow (410ms) for SKU-901", null, "tr-seed-103", now.minusSeconds(60),
                        Map.of("httpStatus", 200, "latencyMs", 410, "syntheticDemo", true)),
                new DemoLogEvent(UUID.randomUUID(), "demo-seed-4", authId, "Authentication Service", "PRODUCTION", "INFO",
                        "Issued RS256 access token pair for customer session", null, "tr-seed-104", now.minusSeconds(30),
                        Map.of("httpStatus", 200, "latencyMs", 19, "syntheticDemo", true))
        );

        List<DemoDetectionRule> rules = List.of(
                new DemoDetectionRule(UUID.randomUUID(), "DB Connection Exhaustion", "ERROR_COUNT", "CRITICAL", 60, "ERROR/FATAL >= 3", "ACTIVE"),
                new DemoDetectionRule(UUID.randomUUID(), "Checkout HTTP Error Rate", "ERROR_RATE", "HIGH", 60, "5xx Rate > 20%", "ACTIVE"),
                new DemoDetectionRule(UUID.randomUUID(), "Cache & API Latency Spike", "LATENCY_THRESHOLD", "HIGH", 60, "p99 Latency > 1000ms", "ACTIVE"),
                new DemoDetectionRule(UUID.randomUUID(), "Critical FATAL Trap", "CRITICAL_EVENT", "CRITICAL", 60, "FATAL event match", "ACTIVE")
        );

        UUID histId = UUID.randomUUID();
        List<DemoIncident> incidents = List.of(new DemoIncident(
                histId, "DEMO-0001", payId, "Payment Service",
                "[Synthetic] Historical HikariPool-1 timeout during flash checkout",
                "HIGH", "RESOLVED", "DETECTION", "hist-hikari-001",
                now.minusSeconds(7200), now.minusSeconds(7020), now.minusSeconds(6300),
                "Terminated idle PostgreSQL reporting session and tuned HikariCP max lifetime.",
                List.of(
                        now.minusSeconds(7200) + " • INCIDENT_CREATED — Baseline resolved incident for RAG historical grounding",
                        now.minusSeconds(6300) + " • STATUS_RESOLVED — Verified HikariCP pool recovery"
                ),
                null
        ));

        List<DemoKnowledgeDoc> docs = List.of(
                new DemoKnowledgeDoc(
                        UUID.randomUUID(),
                        "PostgreSQL HikariPool Connection Exhaustion Runbook (Synthetic)",
                        "RUNBOOK",
                        "DATABASE",
                        "Check pg_stat_activity for idle-in-transaction sessions and compare HikariCP active vs maxPoolSize before killing blocking transactions.",
                        0.96
                ),
                new DemoKnowledgeDoc(
                        UUID.randomUUID(),
                        "Postmortem: Redis Cluster Timeout & Cache-Aside Fallback (Synthetic)",
                        "POSTMORTEM",
                        "CACHE",
                        "When Redis latency exceeds 1500ms, verify circuit breaker threshold and monitor PostgreSQL read pool fallback saturation.",
                        0.89
                ),
                new DemoKnowledgeDoc(
                        UUID.randomUUID(),
                        "RS256 Signing & Payment Gateway 5xx Failover Guide (Synthetic)",
                        "RUNBOOK",
                        "SECURITY",
                        "Inspect JWT key mounting permissions under /app/keys and upstream Stripe/payment gateway circuit breaker metrics.",
                        0.84
                )
        );

        List<DemoNotification> notifications = List.of(new DemoNotification(
                UUID.randomUUID(), "INCIDENT_RESOLVED", "HIGH",
                "Baseline incident DEMO-0001 resolved",
                "Synthetic historical incident available for RAG retrieval verification.",
                histId, true, true, now.minusSeconds(6300)
        ));

        return new DemoSessionSnapshot(
                sessionId,
                "Commerce Platform",
                "demo_" + sessionId.toString().substring(0, 8),
                DEMO_MODE_LABEL,
                now,
                expiresAt,
                services,
                logs,
                rules,
                incidents,
                docs,
                notifications,
                List.of(new DemoPipelineStep("0. Sandbox Ready", "Isolated Commerce Platform tenant initialized (external alerts disabled)", now)),
                new DemoQuotaState(0, config.maxSimulationsPerSession(), 0, config.maxAiAnalysesPerSession())
        );
    }

    private String normalizeClient(String clientKey) {
        return (clientKey == null || clientKey.isBlank()) ? "anonymous" : clientKey.trim();
    }

    private String generateToken() {
        byte[] bytes = new byte[24];
        SECURE_RANDOM.nextBytes(bytes);
        return "iiq_demo_" + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String sha256Hex(String input) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
