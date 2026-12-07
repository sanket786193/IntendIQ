package com.incidentiq.detection.application.usecase;

import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.detection.application.command.CreateDetectionRuleCommand;
import com.incidentiq.detection.application.command.SimulateDetectionRuleCommand;
import com.incidentiq.detection.application.command.UpdateDetectionRuleCommand;
import com.incidentiq.detection.application.port.in.DetectionManagementUseCase;
import com.incidentiq.detection.application.port.in.DetectionQueryPort;
import com.incidentiq.detection.application.port.out.DetectionCandidateRepositoryPort;
import com.incidentiq.detection.application.port.out.DetectionConfigPort;
import com.incidentiq.detection.application.port.out.DetectionEvidenceRepositoryPort;
import com.incidentiq.detection.application.port.out.DetectionRuleRepositoryPort;
import com.incidentiq.detection.application.query.ListDetectionCandidatesQuery;
import com.incidentiq.detection.application.registry.DetectionStrategyRegistry;
import com.incidentiq.detection.application.result.DetectionCandidateResult;
import com.incidentiq.detection.application.result.DetectionRuleResult;
import com.incidentiq.detection.application.result.RuleSimulationResult;
import com.incidentiq.detection.application.result.RuleSimulationResult.SimulatedDetectionSample;
import com.incidentiq.detection.domain.algorithm.ErrorFingerprintGenerator;
import com.incidentiq.detection.domain.algorithm.SlidingWindowAggregator.BoundedWindowBuffer;
import com.incidentiq.detection.domain.algorithm.SlidingWindowAggregator.BoundedWindowBuffer.WindowObservation;
import com.incidentiq.detection.domain.exception.DetectionCandidateNotFoundException;
import com.incidentiq.detection.domain.exception.DetectionRuleLimitExceededException;
import com.incidentiq.detection.domain.exception.DetectionRuleNotFoundException;
import com.incidentiq.detection.domain.exception.DetectionSimulationLimitExceededException;
import com.incidentiq.detection.domain.exception.DetectionStateConflictException;
import com.incidentiq.detection.domain.exception.InvalidDetectionRuleException;
import com.incidentiq.detection.domain.exception.InvalidDetectionWindowException;
import com.incidentiq.detection.domain.model.DetectionCandidate;
import com.incidentiq.detection.domain.model.DetectionEventInput;
import com.incidentiq.detection.domain.model.DetectionEvidence;
import com.incidentiq.detection.domain.model.DetectionResult;
import com.incidentiq.detection.domain.model.DetectionRule;
import com.incidentiq.detection.domain.model.DetectionWindow;
import com.incidentiq.detection.domain.model.GroupingStrategy;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import com.incidentiq.detection.domain.model.RecoveryConfig;
import com.incidentiq.detection.domain.model.RuleCondition;
import com.incidentiq.detection.domain.model.RuleStatus;
import com.incidentiq.detection.domain.model.RuleType;
import com.incidentiq.detection.domain.model.ThresholdConfig;
import com.incidentiq.detection.domain.service.ObservationClassifier;
import com.incidentiq.detection.domain.service.ObservationClassifier.ClassifiedObservation;
import com.incidentiq.detection.domain.service.ObservationClassifier.ObservationKind;
import com.incidentiq.ingestion.application.port.in.LogHistoryQueryPort;
import com.incidentiq.ingestion.application.port.in.LogHistoryQueryPort.HistoricalLogSample;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.reliability.application.port.DistributedCachePort;
import com.incidentiq.reliability.application.support.PostCommitCacheInvalidation;
import com.incidentiq.reliability.domain.CacheKeyBuilder;
import com.incidentiq.service.application.port.in.ServiceDirectoryPort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DetectionManagementService implements DetectionManagementUseCase, DetectionQueryPort {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_SIMULATION_SAMPLES = 50;

    private final ProjectAccessPort projectAccessPort;
    private final ServiceDirectoryPort serviceDirectoryPort;
    private final LogHistoryQueryPort logHistoryQueryPort;
    private final DetectionRuleRepositoryPort ruleRepository;
    private final DetectionCandidateRepositoryPort candidateRepository;
    private final DetectionEvidenceRepositoryPort evidenceRepository;
    private final DetectionStrategyRegistry strategyRegistry;
    private final DetectionConfigPort config;
    private final RecordResourceAuditUseCase resourceAuditUseCase;
    private final Clock clock;
    private final ErrorFingerprintGenerator fingerprintGenerator = new ErrorFingerprintGenerator();
    private DistributedCachePort cachePort;

    public DetectionManagementService(
            ProjectAccessPort projectAccessPort,
            ServiceDirectoryPort serviceDirectoryPort,
            LogHistoryQueryPort logHistoryQueryPort,
            DetectionRuleRepositoryPort ruleRepository,
            DetectionCandidateRepositoryPort candidateRepository,
            DetectionEvidenceRepositoryPort evidenceRepository,
            DetectionStrategyRegistry strategyRegistry,
            DetectionConfigPort config,
            RecordResourceAuditUseCase resourceAuditUseCase,
            Clock clock
    ) {
        this.projectAccessPort = projectAccessPort;
        this.serviceDirectoryPort = serviceDirectoryPort;
        this.logHistoryQueryPort = logHistoryQueryPort;
        this.ruleRepository = ruleRepository;
        this.candidateRepository = candidateRepository;
        this.evidenceRepository = evidenceRepository;
        this.strategyRegistry = strategyRegistry;
        this.config = config;
        this.resourceAuditUseCase = resourceAuditUseCase;
        this.clock = clock;
    }

    @Autowired(required = false)
    public void setCachePort(DistributedCachePort cachePort) {
        this.cachePort = cachePort;
    }

    @Override
    @Transactional
    public DetectionRuleResult createRule(CreateDetectionRuleCommand cmd) {
        projectAccessPort.requireAccess(cmd.projectId(), cmd.actingUserId(), ProjectPermission.MANAGE_DETECTION_RULES);
        validateServiceOwnership(cmd.projectId(), cmd.serviceId());
        validateConfiguredBounds(cmd.windowSeconds(), cmd.cooldownSeconds());

        if (ruleRepository.countNonArchivedByProjectId(cmd.projectId()) >= config.maxRulesPerProject()) {
            throw new DetectionRuleLimitExceededException(
                    "Project has reached maximum configured detection rule limit of " + config.maxRulesPerProject()
            );
        }
        if (ruleRepository.existsNonArchivedByProjectIdAndName(cmd.projectId(), cmd.name().trim())) {
            throw new DetectionStateConflictException("A non-archived rule with this name already exists in project", null);
        }

        Instant now = Instant.now(clock);
        DetectionRule rule = new DetectionRule(
                UUID.randomUUID(),
                cmd.projectId(),
                cmd.serviceId(),
                cmd.name(),
                cmd.description(),
                cmd.ruleType(),
                RuleStatus.ACTIVE,
                cmd.environment(),
                cmd.conditions(),
                cmd.groupingStrategy(),
                cmd.thresholdConfig(),
                cmd.windowSeconds(),
                cmd.minimumSamples(),
                cmd.severity(),
                cmd.cooldownSeconds(),
                cmd.recoveryConfig(),
                null,
                1,
                cmd.actingUserId(),
                now,
                now,
                0L
        );

        DetectionRule saved = ruleRepository.saveNew(rule);
        recordRuleAudit(cmd.actingUserId(), saved, ResourceAuditAction.DETECTION_RULE_CREATED,
                Map.of("ruleType", saved.ruleType().name(), "revision", saved.revision()));
        PostCommitCacheInvalidation.evictProjectScopeAfterCommit(cachePort, saved.projectId());
        return DetectionRuleResult.from(saved, resolveServiceName(saved.projectId(), saved.serviceId()));
    }

    @Override
    @Transactional
    public DetectionRuleResult updateRule(UpdateDetectionRuleCommand cmd) {
        projectAccessPort.requireAccess(cmd.projectId(), cmd.actingUserId(), ProjectPermission.MANAGE_DETECTION_RULES);
        DetectionRule existing = ruleRepository.findByIdAndProjectId(cmd.ruleId(), cmd.projectId())
                .orElseThrow(() -> new DetectionRuleNotFoundException("Detection rule not found"));

        UUID nextServiceId = cmd.serviceId() != null ? cmd.serviceId() : existing.serviceId();
        validateServiceOwnership(cmd.projectId(), nextServiceId);

        int nextWindow = cmd.windowSeconds() != null ? cmd.windowSeconds() : existing.windowSeconds();
        int nextCooldown = cmd.cooldownSeconds() != null ? cmd.cooldownSeconds() : existing.cooldownSeconds();
        validateConfiguredBounds(nextWindow, nextCooldown);

        if (cmd.name() != null && !cmd.name().trim().equalsIgnoreCase(existing.name())
                && ruleRepository.existsNonArchivedByProjectIdAndName(cmd.projectId(), cmd.name().trim())) {
            throw new DetectionStateConflictException("A non-archived rule with this name already exists in project", null);
        }

        Instant now = Instant.now(clock);
        DetectionRule revised = existing.withRevisionUpdate(
                nextServiceId,
                cmd.name(),
                cmd.description(),
                cmd.environment() != null ? cmd.environment() : existing.environment(),
                cmd.conditions(),
                cmd.groupingStrategy(),
                cmd.thresholdConfig(),
                nextWindow,
                cmd.minimumSamples() != null ? cmd.minimumSamples() : existing.minimumSamples(),
                cmd.severity(),
                nextCooldown,
                cmd.recoveryConfig(),
                now
        );

        DetectionRule saved = ruleRepository.update(revised);
        recordRuleAudit(cmd.actingUserId(), saved, ResourceAuditAction.DETECTION_RULE_UPDATED,
                Map.of("newRevision", saved.revision()));
        PostCommitCacheInvalidation.evictProjectScopeAfterCommit(cachePort, saved.projectId());
        return DetectionRuleResult.from(saved, resolveServiceName(saved.projectId(), saved.serviceId()));
    }

    @Override
    @Transactional
    public DetectionRuleResult enableRule(UUID projectId, UUID ruleId, UUID actingUserId) {
        return transitionStatus(projectId, ruleId, actingUserId, RuleStatus.ACTIVE, ResourceAuditAction.DETECTION_RULE_ENABLED);
    }

    @Override
    @Transactional
    public DetectionRuleResult disableRule(UUID projectId, UUID ruleId, UUID actingUserId) {
        return transitionStatus(projectId, ruleId, actingUserId, RuleStatus.DISABLED, ResourceAuditAction.DETECTION_RULE_DISABLED);
    }

    @Override
    @Transactional
    public DetectionRuleResult archiveRule(UUID projectId, UUID ruleId, UUID actingUserId) {
        return transitionStatus(projectId, ruleId, actingUserId, RuleStatus.ARCHIVED, ResourceAuditAction.DETECTION_RULE_ARCHIVED);
    }

    @Override
    @Transactional
    public DetectionRuleResult suppressRule(UUID projectId, UUID ruleId, UUID actingUserId, Instant suppressedUntil) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.MANAGE_DETECTION_RULES);
        DetectionRule existing = ruleRepository.findByIdAndProjectId(ruleId, projectId)
                .orElseThrow(() -> new DetectionRuleNotFoundException("Detection rule not found"));
        Instant now = Instant.now(clock);
        DetectionRule updated = ruleRepository.update(existing.withSuppressedUntil(suppressedUntil, now));
        ResourceAuditAction action = suppressedUntil == null
                ? ResourceAuditAction.DETECTION_RULE_UNSUPPRESSED
                : ResourceAuditAction.DETECTION_RULE_SUPPRESSED;
        recordRuleAudit(actingUserId, updated, action,
                Map.of("suppressedUntil", suppressedUntil != null ? suppressedUntil.toString() : "CLEARED"));
        PostCommitCacheInvalidation.evictProjectScopeAfterCommit(cachePort, projectId);
        return DetectionRuleResult.from(updated, resolveServiceName(projectId, updated.serviceId()));
    }

    @Override
    @Transactional
    public List<DetectionRuleResult> initializeDefaultRules(UUID projectId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.MANAGE_DETECTION_RULES);
        Instant now = Instant.now(clock);
        List<DetectionRule> templates = List.of(
                new DetectionRule(
                        UUID.randomUUID(), projectId, null,
                        "Repeated application errors",
                        "Triggers when 5 matching ERROR/FATAL events with the same fingerprint occur within 60 seconds",
                        RuleType.ERROR_COUNT, RuleStatus.ACTIVE, null,
                        new RuleCondition(Set.of("ERROR", "FATAL"), Set.of(), Set.of(), List.of(), null, Set.of()),
                        GroupingStrategy.ERROR_FINGERPRINT,
                        ThresholdConfig.forErrorCount(5),
                        60, 1, IncidentSeverity.HIGH, 300,
                        new RecoveryConfig(1.0, 60, 1), null, 1, actingUserId, now, now, 0L
                ),
                new DetectionRule(
                        UUID.randomUUID(), projectId, null,
                        "High HTTP error rate",
                        "Triggers when >=10% of completed HTTP requests fail across >=100 samples within 5 minutes",
                        RuleType.ERROR_RATE, RuleStatus.ACTIVE, null,
                        new RuleCondition(Set.of(), Set.of(), Set.of(), List.of(), "HTTP_REQUEST_COMPLETED", Set.of(500, 502, 503, 504)),
                        GroupingStrategy.SERVICE,
                        ThresholdConfig.forErrorRate(10.0),
                        300, 100, IncidentSeverity.HIGH, 300,
                        new RecoveryConfig(5.0, 120, 10), null, 1, actingUserId, now, now, 0L
                ),
                new DetectionRule(
                        UUID.randomUUID(), projectId, null,
                        "Repeated slow API requests",
                        "Triggers when >=10 completed HTTP requests exceed 2000ms within 5 minutes",
                        RuleType.LATENCY_THRESHOLD, RuleStatus.ACTIVE, null,
                        new RuleCondition(Set.of(), Set.of(), Set.of(), List.of(), "HTTP_REQUEST_COMPLETED", Set.of()),
                        GroupingStrategy.SERVICE,
                        ThresholdConfig.forLatency(2000L, 10),
                        300, 10, IncidentSeverity.MEDIUM, 300,
                        new RecoveryConfig(3.0, 120, 10), null, 1, actingUserId, now, now, 0L
                ),
                new DetectionRule(
                        UUID.randomUUID(), projectId, null,
                        "Fatal application error",
                        "Immediate CRITICAL detection when any FATAL event is observed",
                        RuleType.CRITICAL_EVENT, RuleStatus.ACTIVE, null,
                        new RuleCondition(Set.of("FATAL"), Set.of(), Set.of("OutOfMemoryError"), List.of(), null, Set.of()),
                        GroupingStrategy.ERROR_FINGERPRINT,
                        ThresholdConfig.forCriticalEvent(),
                        60, 1, IncidentSeverity.CRITICAL, 300,
                        new RecoveryConfig(0.0, 300, 1), null, 1, actingUserId, now, now, 0L
                )
        );

        List<DetectionRuleResult> created = new ArrayList<>();
        for (DetectionRule candidate : templates) {
            if (!ruleRepository.existsNonArchivedByProjectIdAndName(projectId, candidate.name())) {
                if (ruleRepository.countNonArchivedByProjectId(projectId) >= config.maxRulesPerProject()) {
                    throw new DetectionRuleLimitExceededException("Project rule limit reached while initializing defaults");
                }
                DetectionRule saved = ruleRepository.saveNew(candidate);
                recordRuleAudit(actingUserId, saved, ResourceAuditAction.DETECTION_RULE_CREATED,
                        Map.of("defaultTemplate", true, "ruleType", saved.ruleType().name()));
                created.add(DetectionRuleResult.from(saved, null));
            }
        }
        return created;
    }

    @Override
    @Transactional(readOnly = true)
    public DetectionRuleResult getRule(UUID projectId, UUID ruleId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_DETECTIONS);
        if (cachePort != null) {
            return cachePort.getOrLoad(
                    CacheKeyBuilder.detectionRule(projectId, ruleId, 0),
                    Duration.ofMinutes(10),
                    DetectionRuleResult.class,
                    () -> {
                        DetectionRule rule = ruleRepository.findByIdAndProjectId(ruleId, projectId)
                                .orElseThrow(() -> new DetectionRuleNotFoundException("Detection rule not found"));
                        return DetectionRuleResult.from(rule, resolveServiceName(projectId, rule.serviceId()));
                    });
        }
        DetectionRule rule = ruleRepository.findByIdAndProjectId(ruleId, projectId)
                .orElseThrow(() -> new DetectionRuleNotFoundException("Detection rule not found"));
        return DetectionRuleResult.from(rule, resolveServiceName(projectId, rule.serviceId()));
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<DetectionRuleResult> listRules(
            UUID projectId,
            UUID actingUserId,
            RuleType ruleType,
            RuleStatus status,
            int page,
            int size
    ) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_DETECTIONS);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
        List<DetectionRule> rules = ruleRepository.findPageByProjectId(projectId, ruleType, status, safePage, safeSize);
        long total = ruleRepository.countByProjectId(projectId, ruleType, status);

        Set<UUID> serviceIds = rules.stream()
                .map(DetectionRule::serviceId)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, String> serviceNames = serviceIds.isEmpty()
                ? Map.of()
                : serviceDirectoryPort.findServiceNamesByProjectId(projectId, serviceIds);

        List<DetectionRuleResult> content = rules.stream()
                .map(r -> DetectionRuleResult.from(r, r.serviceId() == null ? null : serviceNames.get(r.serviceId())))
                .toList();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / safeSize);
        return new PagedResponse<>(content, safePage, safeSize, total, totalPages, safePage == 0, safePage + 1 >= totalPages);
    }

    @Override
    @Transactional(readOnly = true)
    public RuleSimulationResult simulateRule(SimulateDetectionRuleCommand cmd) {
        projectAccessPort.requireAccess(cmd.projectId(), cmd.actingUserId(), ProjectPermission.MANAGE_DETECTION_RULES);
        DetectionRule rule = ruleRepository.findByIdAndProjectId(cmd.ruleId(), cmd.projectId())
                .orElseThrow(() -> new DetectionRuleNotFoundException("Detection rule not found"));

        if (cmd.startTime() == null || cmd.endTime() == null || cmd.startTime().isAfter(cmd.endTime())) {
            throw new InvalidDetectionWindowException("startTime and endTime must define a valid non-negative range");
        }
        Duration range = Duration.between(cmd.startTime(), cmd.endTime());
        if (range.compareTo(config.simulationMaxDuration()) > 0) {
            throw new DetectionSimulationLimitExceededException(
                    "Simulation time range exceeds maximum of " + config.simulationMaxDuration().toMinutes() + " minutes"
            );
        }
        int maxEvents = cmd.maximumEvents() != null ? cmd.maximumEvents() : config.simulationMaxEvents();
        if (maxEvents < 1 || maxEvents > config.simulationMaxEvents()) {
            throw new DetectionSimulationLimitExceededException(
                    "Simulation maximumEvents must be between 1 and " + config.simulationMaxEvents()
            );
        }

        List<HistoricalLogSample> fetched = logHistoryQueryPort.findBoundedLogsForSimulation(
                cmd.projectId(), rule.serviceId(), rule.environment(), cmd.startTime(), cmd.endTime(), maxEvents + 1
        );
        boolean truncated = fetched.size() > maxEvents;
        List<HistoricalLogSample> samples = truncated ? fetched.subList(0, maxEvents) : fetched;

        Map<String, BoundedWindowBuffer> groupBuffers = new HashMap<>();
        List<SimulatedDetectionSample> violations = new ArrayList<>();
        int totalViolations = 0;

        for (HistoricalLogSample sample : samples) {
            DetectionEventInput event = new DetectionEventInput(
                    null, sample.logId(), sample.sourceEventId(), sample.projectId(), sample.serviceId(),
                    sample.environment(), sample.level(), sample.message(), sample.exceptionType(),
                    sample.loggerName(), sample.topStackFrame(), sample.eventCategory(), sample.requestId(),
                    sample.httpStatus(), sample.durationMs(), sample.traceId(), sample.correlationId(), sample.occurredAt()
            );
            ClassifiedObservation obs = ObservationClassifier.classify(rule, event);
            if (obs.kind() == ObservationKind.IGNORED || obs.kind() == ObservationKind.SERVICE_HEARTBEAT) {
                continue;
            }
            String groupKey = fingerprintGenerator.resolveGroupingFingerprint(rule, event).value();
            if (!groupBuffers.containsKey(groupKey) && groupBuffers.size() >= config.maxActiveGroupsPerRule()) {
                continue;
            }
            BoundedWindowBuffer buffer = groupBuffers.computeIfAbsent(
                    groupKey, k -> new BoundedWindowBuffer(rule.windowSeconds(), config.maxEvidencePerCandidate())
            );
            buffer.record(WindowObservation.of(
                    obs.dedupKey(), event.logId(),
                    event.sourceEventId() != null ? event.sourceEventId() : event.logId().toString(),
                    obs.evidenceType(), event.sanitizedSummary(), event.occurredAt(),
                    obs.isSample(), obs.isError(), obs.isLatencyViolation(), obs.durationMs()
            ));
            DetectionWindow window = buffer.snapshotAt(event.occurredAt());
            DetectionResult eval = strategyRegistry.resolve(rule.ruleType()).evaluate(rule, window, event.occurredAt());
            if (eval.triggered()) {
                totalViolations++;
                if (violations.size() < MAX_SIMULATION_SAMPLES) {
                    violations.add(new SimulatedDetectionSample(
                            eval.windowEnd(), eval.observedValue(), eval.configuredThreshold(),
                            eval.severity().name(), eval.reason()
                    ));
                }
            }
        }

        recordRuleAudit(cmd.actingUserId(), rule, ResourceAuditAction.DETECTION_RULE_SIMULATED,
                Map.of("eventsEvaluated", samples.size(), "thresholdViolations", totalViolations, "truncated", truncated));
        return new RuleSimulationResult(rule.id(), rule.revision(), samples.size(), truncated, totalViolations, violations);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<DetectionCandidateResult> listCandidates(ListDetectionCandidatesQuery query) {
        projectAccessPort.requireAccess(query.projectId(), query.actingUserId(), ProjectPermission.VIEW_DETECTIONS);
        if (query.serviceId() != null && !serviceDirectoryPort.existsInProject(query.projectId(), query.serviceId())) {
            throw new DetectionCandidateNotFoundException("Service not found in project");
        }
        int safePage = Math.max(0, query.page());
        int safeSize = Math.min(Math.max(1, query.size()), MAX_PAGE_SIZE);
        List<DetectionCandidate> candidates = candidateRepository.findPageByProject(
                query.projectId(), query.serviceId(), query.environment(), query.severity(),
                query.ruleId(), query.state(), query.fingerprint(), query.startTime(), query.endTime(),
                safePage, safeSize
        );
        long total = candidateRepository.countByProject(
                query.projectId(), query.serviceId(), query.environment(), query.severity(),
                query.ruleId(), query.state(), query.fingerprint(), query.startTime(), query.endTime()
        );
        Set<UUID> serviceIds = candidates.stream().map(DetectionCandidate::serviceId).collect(Collectors.toSet());
        Map<UUID, String> names = serviceIds.isEmpty()
                ? Map.of()
                : serviceDirectoryPort.findServiceNamesByProjectId(query.projectId(), serviceIds);
        List<DetectionCandidateResult> items = candidates.stream()
                .map(c -> toCandidateResult(c, names.getOrDefault(c.serviceId(), "Unknown Service")))
                .toList();
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / safeSize);
        return new PagedResponse<>(items, safePage, safeSize, total, totalPages, safePage == 0, safePage + 1 >= totalPages);
    }

    @Override
    @Transactional(readOnly = true)
    public DetectionCandidateResult getCandidate(UUID projectId, UUID candidateId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_DETECTIONS);
        DetectionCandidate candidate = candidateRepository.findByIdAndProjectId(candidateId, projectId)
                .orElseThrow(() -> new DetectionCandidateNotFoundException("Detection candidate not found"));
        String svcName = resolveServiceName(projectId, candidate.serviceId());
        return toCandidateResult(candidate, svcName != null ? svcName : "Unknown Service");
    }

    @Override
    @Transactional(readOnly = true)
    public List<DetectionEvidence> getCandidateEvidence(UUID projectId, UUID candidateId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_DETECTIONS);
        candidateRepository.findByIdAndProjectId(candidateId, projectId)
                .orElseThrow(() -> new DetectionCandidateNotFoundException("Detection candidate not found"));
        return evidenceRepository.findByCandidateId(candidateId, config.maxEvidencePerCandidate());
    }

    private DetectionRuleResult transitionStatus(
            UUID projectId,
            UUID ruleId,
            UUID actingUserId,
            RuleStatus targetStatus,
            ResourceAuditAction action
    ) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.MANAGE_DETECTION_RULES);
        DetectionRule existing = ruleRepository.findByIdAndProjectId(ruleId, projectId)
                .orElseThrow(() -> new DetectionRuleNotFoundException("Detection rule not found"));
        DetectionRule updated = ruleRepository.update(existing.withStatus(targetStatus, Instant.now(clock)));
        recordRuleAudit(actingUserId, updated, action, Map.of("status", updated.status().name()));
        PostCommitCacheInvalidation.evictProjectScopeAfterCommit(cachePort, projectId);
        return DetectionRuleResult.from(updated, resolveServiceName(projectId, updated.serviceId()));
    }

    private void validateServiceOwnership(UUID projectId, UUID serviceId) {
        if (serviceId != null && !serviceDirectoryPort.existsInProject(projectId, serviceId)) {
            throw new DetectionRuleNotFoundException("Monitored service not found in project");
        }
    }

    private void validateConfiguredBounds(int windowSeconds, int cooldownSeconds) {
        long maxWin = config.maxWindowDuration().toSeconds();
        if (windowSeconds < 1 || windowSeconds > maxWin) {
            throw new InvalidDetectionWindowException("windowSeconds must be between 1 and " + maxWin);
        }
        long maxCooldown = config.maxCooldownDuration().toSeconds();
        if (cooldownSeconds < 0 || cooldownSeconds > maxCooldown) {
            throw new InvalidDetectionRuleException("cooldownSeconds must be between 0 and " + maxCooldown);
        }
    }

    private String resolveServiceName(UUID projectId, UUID serviceId) {
        if (serviceId == null) {
            return null;
        }
        return serviceDirectoryPort.findServiceNamesByProjectId(projectId, List.of(serviceId)).get(serviceId);
    }

    private void recordRuleAudit(UUID actingUserId, DetectionRule rule, ResourceAuditAction action, Map<String, Object> metadata) {
        resourceAuditUseCase.record(
                actingUserId, rule.projectId(), rule.serviceId(), action,
                "DETECTION_RULE", rule.id(), AuditOutcome.SUCCESS, metadata
        );
    }

    private DetectionCandidateResult toCandidateResult(DetectionCandidate c, String serviceName) {
        double threshold = extractThreshold(c.ruleType(), c.thresholdSnapshotJson());
        return new DetectionCandidateResult(
                c.id(), c.episodeId(), c.projectId(), c.serviceId(), serviceName, c.environment(),
                c.ruleId(), c.ruleRevision(), c.ruleType(), c.fingerprint(), c.fingerprintVersion(),
                c.severity(), c.state(), c.reason(), c.observedValue(), threshold,
                c.occurrenceCount(), c.windowStart(), c.windowEnd(), c.firstDetectedAt(),
                c.lastObservedAt(), c.recoveredAt(), c.recoveryReason()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<DetectionCandidateResult> findCandidateById(UUID projectId, UUID candidateId) {
        if (projectId == null || candidateId == null) {
            return java.util.Optional.empty();
        }
        return candidateRepository.findByIdAndProjectId(candidateId, projectId)
                .map(c -> toCandidateResult(c, resolveServiceName(projectId, c.serviceId())));
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<DetectionCandidateResult> findActiveCandidateByEpisodeId(UUID projectId, UUID episodeId) {
        if (projectId == null || episodeId == null) {
            return java.util.Optional.empty();
        }
        return candidateRepository.findActiveByEpisodeId(episodeId)
                .filter(c -> projectId.equals(c.projectId()))
                .map(c -> toCandidateResult(c, resolveServiceName(projectId, c.serviceId())));
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<DetectionRuleSummary> findRuleSummary(UUID projectId, UUID ruleId) {
        if (projectId == null || ruleId == null) {
            return java.util.Optional.empty();
        }
        return ruleRepository.findByIdAndProjectId(ruleId, projectId)
                .map(r -> new DetectionRuleSummary(
                        r.id(),
                        r.projectId(),
                        r.name(),
                        r.description(),
                        r.ruleType().name(),
                        r.status().name(),
                        r.windowSeconds(),
                        r.cooldownSeconds(),
                        r.severity().name(),
                        r.revision()
                ));
    }

    private double extractThreshold(RuleType type, String json) {
        if (json == null) return 0.0;
        // Lightweight number extraction fallback only for display; exact snapshot is JSONB
        try {
            String key = switch (type) {
                case ERROR_COUNT -> "countThreshold";
                case ERROR_RATE -> "percentageThreshold";
                case LATENCY_THRESHOLD -> "minimumViolations";
                case CRITICAL_EVENT -> "countThreshold";
            };
            int idx = json.indexOf("\"" + key + "\":");
            if (idx >= 0) {
                int start = idx + key.length() + 3;
                int end = start;
                while (end < json.length() && (Character.isDigit(json.charAt(end)) || json.charAt(end) == '.')) {
                    end++;
                }
                if (end > start) {
                    return Double.parseDouble(json.substring(start, end));
                }
            }
        } catch (NumberFormatException ignored) {
        }
        return type == RuleType.CRITICAL_EVENT ? 1.0 : 0.0;
    }
}
