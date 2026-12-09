package com.incidentiq.incident.application.usecase;

import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.detection.application.port.in.DetectionQueryPort;
import com.incidentiq.detection.application.result.DetectionCandidateResult;
import com.incidentiq.incident.application.command.CreateManualIncidentCommand;
import com.incidentiq.incident.application.command.CreateManualIncidentCommand.EvidenceRef;
import com.incidentiq.incident.application.command.ResolveIncidentCommand;
import com.incidentiq.incident.application.command.UpdateIncidentDetailsCommand;
import com.incidentiq.incident.application.port.in.IncidentManagementUseCase;
import com.incidentiq.incident.application.port.out.IncidentConfigPort;
import com.incidentiq.incident.application.port.out.IncidentEvidenceRepositoryPort;
import com.incidentiq.incident.application.port.out.IncidentMetricsPort;
import com.incidentiq.incident.application.port.out.IncidentRepositoryPort;
import com.incidentiq.incident.application.port.out.IncidentRepositoryPort.SearchPageResult;
import com.incidentiq.incident.application.query.ListIncidentsQuery;
import com.incidentiq.incident.application.result.IncidentPageResult;
import com.incidentiq.incident.application.result.IncidentResult;
import com.incidentiq.incident.application.result.IncidentStatisticsResult;
import com.incidentiq.incident.application.usecase.IncidentCursorCodec.CursorPoint;
import com.incidentiq.incident.domain.exception.IncidentAccessDeniedException;
import com.incidentiq.incident.domain.exception.IncidentAlreadyResolvedException;
import com.incidentiq.incident.domain.exception.IncidentNotFoundException;
import com.incidentiq.incident.domain.exception.InvalidIncidentAssignmentException;
import com.incidentiq.incident.domain.exception.InvalidIncidentInputException;
import com.incidentiq.incident.domain.exception.InvalidIncidentReopenException;
import com.incidentiq.incident.domain.exception.InvalidIncidentTransitionException;
import com.incidentiq.incident.domain.exception.InvalidResolutionException;
import com.incidentiq.incident.domain.model.ActorType;
import com.incidentiq.incident.domain.model.Incident;
import com.incidentiq.incident.domain.model.IncidentAssignment;
import com.incidentiq.incident.domain.model.IncidentEvidence;
import com.incidentiq.incident.domain.model.IncidentEvidenceType;
import com.incidentiq.incident.domain.model.IncidentId;
import com.incidentiq.incident.domain.model.IncidentResolution;
import com.incidentiq.incident.domain.model.IncidentResponseCycle;
import com.incidentiq.incident.domain.model.IncidentSeverity;
import com.incidentiq.incident.domain.model.IncidentStatus;
import com.incidentiq.incident.domain.model.IncidentTimelineEventType;
import com.incidentiq.incident.domain.model.ResolutionCategory;
import com.incidentiq.incident.domain.model.RootCauseStatus;
import com.incidentiq.incident.domain.service.IncidentTextSanitizer;
import com.incidentiq.ingestion.application.port.in.LogHistoryQueryPort;
import com.incidentiq.ingestion.application.port.in.LogHistoryQueryPort.SanitizedEvidenceLog;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.application.result.ProjectAccessContext;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.reliability.application.port.DistributedCachePort;
import com.incidentiq.reliability.application.support.PostCommitCacheInvalidation;
import com.incidentiq.reliability.domain.CacheKeyBuilder;
import com.incidentiq.service.application.port.in.ServiceDirectoryPort;
import com.incidentiq.service.application.port.in.ServiceDirectoryPort.ServiceSummary;
import com.incidentiq.user.application.port.in.UserLookupPort;
import com.incidentiq.user.application.result.UserIdentityView;
import com.incidentiq.user.domain.model.UserId;
import com.incidentiq.user.domain.model.UserStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IncidentLifecycleService implements IncidentManagementUseCase {

    private static final Duration MAX_FUTURE_OBSERVED_SKEW = Duration.ofMinutes(5);

    private final ProjectAccessPort projectAccessPort;
    private final ServiceDirectoryPort serviceDirectoryPort;
    private final UserLookupPort userLookupPort;
    private final LogHistoryQueryPort logHistoryQueryPort;
    private final DetectionQueryPort detectionQueryPort;
    private final IncidentRepositoryPort incidentRepository;
    private final IncidentEvidenceRepositoryPort evidenceRepository;
    private final IncidentConfigPort config;
    private final IncidentMetricsPort metrics;
    private final IncidentSupportHelper support;
    private final Clock clock;
    private DistributedCachePort cachePort;

    public IncidentLifecycleService(
            ProjectAccessPort projectAccessPort,
            ServiceDirectoryPort serviceDirectoryPort,
            UserLookupPort userLookupPort,
            LogHistoryQueryPort logHistoryQueryPort,
            DetectionQueryPort detectionQueryPort,
            IncidentRepositoryPort incidentRepository,
            IncidentEvidenceRepositoryPort evidenceRepository,
            IncidentConfigPort config,
            IncidentMetricsPort metrics,
            IncidentSupportHelper support,
            Clock clock
    ) {
        this.projectAccessPort = projectAccessPort;
        this.serviceDirectoryPort = serviceDirectoryPort;
        this.userLookupPort = userLookupPort;
        this.logHistoryQueryPort = logHistoryQueryPort;
        this.detectionQueryPort = detectionQueryPort;
        this.incidentRepository = incidentRepository;
        this.evidenceRepository = evidenceRepository;
        this.config = config;
        this.metrics = metrics;
        this.support = support;
        this.clock = clock;
    }

    @Autowired(required = false)
    public void setCachePort(DistributedCachePort cachePort) {
        this.cachePort = cachePort;
    }

    @Override
    @Transactional
    public IncidentResult createManualIncident(CreateManualIncidentCommand command) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                command.projectId(), command.actingUserId(), ProjectPermission.MANAGE_INCIDENTS
        );
        support.ensureProjectActive(access);

        String idempotencyKey = command.idempotencyKey() == null || command.idempotencyKey().isBlank()
                ? null
                : command.idempotencyKey().trim();
        if (idempotencyKey != null) {
            if (idempotencyKey.length() > 128) {
                throw new InvalidIncidentInputException("idempotencyKey must not exceed 128 characters");
            }
            Optional<Incident> existing = incidentRepository.findByManualIdempotencyKey(
                    command.projectId(), idempotencyKey
            );
            if (existing.isPresent()) {
                return support.toResult(existing.get());
            }
        }

        ServiceSummary service = serviceDirectoryPort.findServiceSummary(command.projectId(), command.serviceId())
                .orElseThrow(() -> new IncidentNotFoundException("Monitored service not found in project"));
        if ("ARCHIVED".equalsIgnoreCase(service.status())) {
            throw new InvalidIncidentInputException("Cannot create incident for an ARCHIVED service");
        }

        Instant now = Instant.now(clock);
        Instant firstObservedAt = command.firstObservedAt();
        if (firstObservedAt != null && firstObservedAt.isAfter(now.plus(MAX_FUTURE_OBSERVED_SKEW))) {
            throw new InvalidIncidentInputException("firstObservedAt exceeds allowed future skew");
        }

        String reference = incidentRepository.nextIncidentReference(command.projectId());
        Incident incident = Incident.createManual(
                IncidentId.random(),
                command.projectId(),
                command.serviceId(),
                reference,
                command.title(),
                command.description(),
                command.severity(),
                service.environment(),
                idempotencyKey,
                firstObservedAt != null ? firstObservedAt : now,
                command.actingUserId(),
                now,
                config.maxTitleLength(),
                config.maxDescriptionLength()
        );

        Incident saved = idempotencyKey != null
                ? incidentRepository.insertManualIgnoringIdempotencyConflict(incident)
                : incidentRepository.insertNew(incident);
        if (saved == null) {
            Incident winner = incidentRepository.findByManualIdempotencyKey(command.projectId(), idempotencyKey)
                    .orElseThrow(() -> new InvalidIncidentInputException("Concurrent idempotency key conflict"));
            return support.toResult(winner);
        }
        UUID incidentId = saved.getId().value();

        incidentRepository.insertResponseCycle(new IncidentResponseCycle(
                UUID.randomUUID(), incidentId, 1, now, null, null, null
        ));

        attachInitialEvidenceRefs(saved, command.evidenceRefs(), command.actingUserId(), now);

        support.appendTimeline(
                incidentId,
                IncidentTimelineEventType.INCIDENT_CREATED,
                ActorType.USER,
                command.actingUserId(),
                null,
                IncidentStatus.OPEN,
                "Manual incident " + reference + " created (" + saved.getSeverity() + ")",
                Map.of("source", "MANUAL", "severity", saved.getSeverity().name()),
                null,
                now,
                now
        );

        support.publishOutboxLifecycleEvent(
                "INCIDENT_CREATED",
                saved,
                null,
                null,
                null,
                null,
                saved.getTitle(),
                null,
                now
        );

        support.recordAudit(
                command.actingUserId(),
                saved.getProjectId(),
                saved.getServiceId(),
                ResourceAuditAction.INCIDENT_CREATED,
                incidentId,
                Map.of("source", "MANUAL", "reference", reference, "severity", saved.getSeverity().name())
        );

        metrics.recordCreated("MANUAL");
        PostCommitCacheInvalidation.evictProjectScopeAfterCommit(cachePort, saved.getProjectId());
        return support.toResult(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public IncidentResult getIncident(UUID projectId, UUID incidentId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_INCIDENTS);
        Incident incident = incidentRepository.findByIdAndProjectId(incidentId, projectId)
                .orElseThrow(() -> new IncidentNotFoundException("Incident not found"));
        return support.toResult(incident);
    }

    @Override
    @Transactional(readOnly = true)
    public IncidentPageResult listIncidents(ListIncidentsQuery query) {
        projectAccessPort.requireAccess(query.projectId(), query.actingUserId(), ProjectPermission.VIEW_INCIDENTS);
        if (query.createdFrom() != null && query.createdTo() != null) {
            if (query.createdFrom().isAfter(query.createdTo())) {
                throw new InvalidIncidentInputException("createdFrom must not be after createdTo");
            }
            if (Duration.between(query.createdFrom(), query.createdTo()).toDays() > config.maxReportingPeriodDays()) {
                throw new InvalidIncidentInputException(
                        "createdFrom/createdTo range must not exceed " + config.maxReportingPeriodDays() + " days"
                );
            }
        }
        if (query.resolvedFrom() != null && query.resolvedTo() != null) {
            if (query.resolvedFrom().isAfter(query.resolvedTo())) {
                throw new InvalidIncidentInputException("resolvedFrom must not be after resolvedTo");
            }
            if (Duration.between(query.resolvedFrom(), query.resolvedTo()).toDays() > config.maxReportingPeriodDays()) {
                throw new InvalidIncidentInputException(
                        "resolvedFrom/resolvedTo range must not exceed " + config.maxReportingPeriodDays() + " days"
                );
            }
        }
        int limit = query.limit() <= 0 ? 50 : query.limit();
        if (limit > config.maxPageSize()) {
            throw new InvalidIncidentInputException("limit must not exceed " + config.maxPageSize());
        }
        int page = Math.max(0, query.page());
        if (page > 1000) {
            throw new InvalidIncidentInputException("page must not exceed 1000; use cursor pagination for deep history");
        }
        CursorPoint cursor = IncidentCursorCodec.decode(query.cursor());
        if (cursor != null && query.sortBy() != null && !query.sortBy().isBlank()
                && !"createdAt".equals(query.sortBy().trim())) {
            throw new InvalidIncidentInputException("Cursor pagination is only supported with sortBy=createdAt");
        }

        ListIncidentsQuery normalizedQuery = new ListIncidentsQuery(
                query.projectId(), query.actingUserId(), query.status(), query.severity(),
                query.serviceId(), query.environment(), query.assignedTo(), query.unassignedOnly(),
                query.source(), query.detectionRuleId(), query.createdFrom(), query.createdTo(),
                query.resolvedFrom(), query.resolvedTo(), query.reference(), query.keyword(),
                query.reopenedOnly(), query.sortBy(), query.sortDirection(), query.cursor(),
                page, limit
        );

        SearchPageResult result = incidentRepository.search(
                normalizedQuery,
                cursor != null ? cursor.timestamp() : null,
                cursor != null ? cursor.id() : null
        );
        List<IncidentResult> content = support.toResultList(query.projectId(), result.items());
        String nextCursor = null;
        if (result.hasMore() && !result.items().isEmpty()) {
            Incident last = result.items().getLast();
            nextCursor = IncidentCursorCodec.encode(last.getCreatedAt(), last.getId().value());
        }
        int totalPages = (int) Math.ceil(result.totalElements() / (double) limit);
        return new IncidentPageResult(
                content,
                page,
                limit,
                result.totalElements(),
                totalPages,
                nextCursor,
                cursor == null && page == 0,
                !result.hasMore(),
                result.hasMore()
        );
    }

    @Override
    @Transactional
    public IncidentResult updateDetails(UpdateIncidentDetailsCommand command) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                command.projectId(), command.actingUserId(), ProjectPermission.MANAGE_INCIDENTS
        );
        support.ensureProjectActive(access);

        Incident incident = support.loadIncidentForMutation(
                command.projectId(), command.incidentId(), command.expectedVersion()
        );
        long expectedVersion = incident.getVersion();
        Instant now = Instant.now(clock);
        try {
            incident.updateDetails(
                    command.title(),
                    command.description(),
                    command.investigationSummary(),
                    command.suspectedCause(),
                    now,
                    config.maxTitleLength(),
                    config.maxDescriptionLength()
            );
        } catch (InvalidIncidentTransitionException ex) {
            metrics.recordTransitionFailure();
            throw ex;
        }
        Incident saved = support.saveMutationWithVersionCheck(incident, expectedVersion);

        support.recordAudit(
                command.actingUserId(), saved.getProjectId(), saved.getServiceId(),
                ResourceAuditAction.INCIDENT_UPDATED, saved.getId().value(),
                Map.of("version", saved.getVersion())
        );
        return support.toResult(saved);
    }

    @Override
    @Transactional
    public IncidentResult acknowledge(UUID projectId, UUID incidentId, UUID actingUserId, Long expectedVersion) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.MANAGE_INCIDENTS
        );
        support.ensureProjectActive(access);

        Incident incident = support.loadIncidentForMutation(projectId, incidentId, expectedVersion);
        if (incident.getStatus() == IncidentStatus.ACKNOWLEDGED) {
            return support.toResult(incident); // Idempotent repeated acknowledgment
        }

        long currentVersion = incident.getVersion();
        IncidentStatus previousStatus = incident.getStatus();
        Instant now = Instant.now(clock);
        try {
            incident.acknowledge(actingUserId, now);
        } catch (InvalidIncidentTransitionException ex) {
            metrics.recordTransitionFailure();
            throw ex;
        }

        Incident saved = support.saveMutationWithVersionCheck(incident, currentVersion);

        IncidentResponseCycle cycle = incidentRepository.findCurrentResponseCycle(incidentId).orElse(null);
        Duration tta = Duration.ZERO;
        if (cycle != null && cycle.acknowledgedAt() == null) {
            IncidentResponseCycle updatedCycle = cycle.acknowledge(now);
            incidentRepository.updateResponseCycle(updatedCycle);
            tta = Duration.between(cycle.openedAt(), now).isNegative()
                    ? Duration.ZERO
                    : Duration.between(cycle.openedAt(), now);
        }

        support.appendTimeline(
                incidentId,
                IncidentTimelineEventType.INCIDENT_ACKNOWLEDGED,
                ActorType.USER,
                actingUserId,
                previousStatus,
                saved.getStatus(),
                "Incident acknowledged",
                Map.of("assignedTo", saved.getAssignedTo() != null ? saved.getAssignedTo().toString() : ""),
                null,
                now,
                now
        );

        support.publishOutboxLifecycleEvent(
                "INCIDENT_ACKNOWLEDGED",
                saved,
                null,
                previousStatus.name(),
                null,
                null,
                "Acknowledged by responder",
                null,
                now
        );

        support.recordAudit(
                actingUserId, saved.getProjectId(), saved.getServiceId(),
                ResourceAuditAction.INCIDENT_ACKNOWLEDGED, incidentId,
                Map.of("previousStatus", previousStatus.name(), "newStatus", saved.getStatus().name())
        );
        metrics.recordAcknowledged(tta);
        return support.toResult(saved);
    }

    @Override
    @Transactional
    public IncidentResult assign(
            UUID projectId,
            UUID incidentId,
            UUID actingUserId,
            UUID assigneeUserId,
            String reason,
            Long expectedVersion
    ) {
        if (assigneeUserId == null) {
            throw new InvalidIncidentAssignmentException("assigneeUserId is required");
        }
        ProjectPermission required = actingUserId.equals(assigneeUserId)
                ? ProjectPermission.MANAGE_INCIDENTS
                : ProjectPermission.ASSIGN_INCIDENTS;
        ProjectAccessContext access = projectAccessPort.requireAccess(projectId, actingUserId, required);
        support.ensureProjectActive(access);

        UserIdentityView assigneeView = userLookupPort.findIdentityById(UserId.of(assigneeUserId))
                .orElseThrow(() -> new InvalidIncidentAssignmentException("Assignee user does not exist"));
        if (assigneeView.status() != UserStatus.ACTIVE) {
            throw new InvalidIncidentAssignmentException("Assignee user is not ACTIVE");
        }
        ProjectRole assigneeRole = projectAccessPort.findMemberRole(projectId, assigneeUserId)
                .orElseThrow(() -> new InvalidIncidentAssignmentException(
                        "Assignee user is not a member of project " + projectId
                ));
        if (!ProjectPermission.MANAGE_INCIDENTS.isAllowed(assigneeRole)) {
            throw new InvalidIncidentAssignmentException(
                    "Project role " + assigneeRole + " cannot be assigned as an incident responder"
            );
        }

        Incident incident = support.loadIncidentForMutation(projectId, incidentId, expectedVersion);
        long currentVersion = incident.getVersion();
        Instant now = Instant.now(clock);
        UUID previousAssignee = incident.assign(assigneeUserId, now);
        Incident saved = support.saveMutationWithVersionCheck(incident, currentVersion);

        String cleanReason = IncidentTextSanitizer.sanitizeAndBound(reason, 1000);
        incidentRepository.insertAssignmentHistory(new IncidentAssignment(
                UUID.randomUUID(), incidentId, previousAssignee, assigneeUserId, actingUserId, cleanReason, now
        ));

        support.appendTimeline(
                incidentId,
                IncidentTimelineEventType.INCIDENT_ASSIGNED,
                ActorType.USER,
                actingUserId,
                saved.getStatus(),
                saved.getStatus(),
                "Incident assigned to " + IncidentSupportHelper.formatDisplayName(assigneeView),
                Map.of(
                        "assigneeUserId", assigneeUserId.toString(),
                        "previousAssigneeId", previousAssignee != null ? previousAssignee.toString() : ""
                ),
                null,
                now,
                now
        );

        support.publishOutboxLifecycleEvent(
                "INCIDENT_ASSIGNED",
                saved,
                null,
                saved.getStatus().name(),
                previousAssignee,
                null,
                cleanReason,
                null,
                now
        );

        support.recordAudit(
                actingUserId, saved.getProjectId(), saved.getServiceId(),
                ResourceAuditAction.INCIDENT_ASSIGNED, incidentId,
                Map.of("assigneeUserId", assigneeUserId.toString())
        );
        metrics.recordAssigned();
        return support.toResult(saved);
    }

    @Override
    @Transactional
    public IncidentResult unassign(
            UUID projectId,
            UUID incidentId,
            UUID actingUserId,
            String reason,
            Long expectedVersion
    ) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.MANAGE_INCIDENTS
        );
        support.ensureProjectActive(access);

        Incident incident = support.loadIncidentForMutation(projectId, incidentId, expectedVersion);
        boolean isSelfUnassign = actingUserId.equals(incident.getAssignedTo());
        if (!isSelfUnassign && !ProjectPermission.ASSIGN_INCIDENTS.isAllowed(access.memberRole())) {
            throw new IncidentAccessDeniedException("Only OWNER or MAINTAINER may unassign another responder");
        }

        long currentVersion = incident.getVersion();
        Instant now = Instant.now(clock);
        UUID previousAssignee = incident.unassign(now);
        Incident saved = support.saveMutationWithVersionCheck(incident, currentVersion);

        String cleanReason = IncidentTextSanitizer.sanitizeAndBound(reason, 1000);
        incidentRepository.insertAssignmentHistory(new IncidentAssignment(
                UUID.randomUUID(), incidentId, previousAssignee, null, actingUserId, cleanReason, now
        ));

        support.appendTimeline(
                incidentId,
                IncidentTimelineEventType.INCIDENT_UNASSIGNED,
                ActorType.USER,
                actingUserId,
                saved.getStatus(),
                saved.getStatus(),
                "Incident unassigned",
                Map.of("previousAssigneeId", previousAssignee.toString()),
                null,
                now,
                now
        );

        support.publishOutboxLifecycleEvent(
                "INCIDENT_UNASSIGNED",
                saved,
                null,
                saved.getStatus().name(),
                previousAssignee,
                null,
                cleanReason,
                null,
                now
        );

        support.recordAudit(
                actingUserId, saved.getProjectId(), saved.getServiceId(),
                ResourceAuditAction.INCIDENT_UNASSIGNED, incidentId,
                Map.of("previousAssigneeId", previousAssignee.toString())
        );
        return support.toResult(saved);
    }

    @Override
    @Transactional
    public IncidentResult startInvestigation(
            UUID projectId,
            UUID incidentId,
            UUID actingUserId,
            String investigationSummary,
            String suspectedCause,
            Long expectedVersion
    ) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.MANAGE_INCIDENTS
        );
        support.ensureProjectActive(access);

        Incident incident = support.loadIncidentForMutation(projectId, incidentId, expectedVersion);
        long currentVersion = incident.getVersion();
        Instant now = Instant.now(clock);
        IncidentStatus previousStatus;
        try {
            previousStatus = incident.startInvestigation(
                    actingUserId, investigationSummary, suspectedCause, now, config.maxDescriptionLength()
            );
        } catch (InvalidIncidentTransitionException ex) {
            metrics.recordTransitionFailure();
            throw ex;
        }
        Incident saved = support.saveMutationWithVersionCheck(incident, currentVersion);

        if (previousStatus != IncidentStatus.INVESTIGATING) {
            support.appendTimeline(
                    incidentId,
                    IncidentTimelineEventType.INVESTIGATION_STARTED,
                    ActorType.USER,
                    actingUserId,
                    previousStatus,
                    IncidentStatus.INVESTIGATING,
                    "Incident investigation started",
                    Map.of(),
                    null,
                    now,
                    now
            );

            support.publishOutboxLifecycleEvent(
                    "INCIDENT_INVESTIGATION_STARTED",
                    saved,
                    null,
                    previousStatus.name(),
                    null,
                    null,
                    "Investigation started",
                    null,
                    now
            );
        }

        support.recordAudit(
                actingUserId, saved.getProjectId(), saved.getServiceId(),
                ResourceAuditAction.INCIDENT_INVESTIGATION_STARTED, incidentId,
                Map.of("previousStatus", previousStatus.name(), "newStatus", saved.getStatus().name())
        );
        return support.toResult(saved);
    }

    @Override
    @Transactional
    public IncidentResult changeSeverity(
            UUID projectId,
            UUID incidentId,
            UUID actingUserId,
            IncidentSeverity severity,
            String reason,
            Long expectedVersion
    ) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.MANAGE_INCIDENTS
        );
        support.ensureProjectActive(access);

        Incident incident = support.loadIncidentForMutation(projectId, incidentId, expectedVersion);
        long currentVersion = incident.getVersion();
        Instant now = Instant.now(clock);
        String cleanReason = IncidentTextSanitizer.sanitizeAndBound(reason, 1000);
        IncidentSeverity previous = incident.changeSeverity(severity, cleanReason, now);
        Incident saved = support.saveMutationWithVersionCheck(incident, currentVersion);

        support.appendTimeline(
                incidentId,
                IncidentTimelineEventType.SEVERITY_CHANGED,
                ActorType.USER,
                actingUserId,
                saved.getStatus(),
                saved.getStatus(),
                "Severity changed from " + previous + " to " + severity + ": " + cleanReason,
                Map.of("previousSeverity", previous.name(), "newSeverity", severity.name()),
                null,
                now,
                now
        );

        support.publishOutboxLifecycleEvent(
                "INCIDENT_SEVERITY_CHANGED",
                saved,
                previous.name(),
                saved.getStatus().name(),
                null,
                null,
                cleanReason,
                null,
                now
        );

        support.recordAudit(
                actingUserId, saved.getProjectId(), saved.getServiceId(),
                ResourceAuditAction.INCIDENT_SEVERITY_CHANGED, incidentId,
                Map.of("previousSeverity", previous.name(), "newSeverity", severity.name())
        );
        return support.toResult(saved);
    }

    @Override
    @Transactional
    public IncidentResult mitigate(
            UUID projectId,
            UUID incidentId,
            UUID actingUserId,
            String summary,
            Long expectedVersion
    ) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.MANAGE_INCIDENTS
        );
        support.ensureProjectActive(access);

        Incident incident = support.loadIncidentForMutation(projectId, incidentId, expectedVersion);
        long currentVersion = incident.getVersion();
        Instant now = Instant.now(clock);
        IncidentStatus previousStatus;
        try {
            previousStatus = incident.mitigate(summary, now, config.maxDescriptionLength());
        } catch (InvalidIncidentTransitionException ex) {
            metrics.recordTransitionFailure();
            throw ex;
        }
        Incident saved = support.saveMutationWithVersionCheck(incident, currentVersion);

        incidentRepository.findCurrentResponseCycle(incidentId)
                .ifPresent(cycle -> incidentRepository.updateResponseCycle(cycle.mitigate(now)));

        support.appendTimeline(
                incidentId,
                IncidentTimelineEventType.INCIDENT_MITIGATED,
                ActorType.USER,
                actingUserId,
                previousStatus,
                IncidentStatus.MITIGATED,
                "Incident mitigated: " + saved.getMitigationSummary(),
                Map.of(),
                null,
                now,
                now
        );

        support.publishOutboxLifecycleEvent(
                "INCIDENT_MITIGATED",
                saved,
                null,
                previousStatus.name(),
                null,
                null,
                saved.getMitigationSummary(),
                null,
                now
        );

        support.recordAudit(
                actingUserId, saved.getProjectId(), saved.getServiceId(),
                ResourceAuditAction.INCIDENT_MITIGATED, incidentId,
                Map.of("previousStatus", previousStatus.name())
        );
        metrics.recordMitigated();
        return support.toResult(saved);
    }

    @Override
    @Transactional
    public IncidentResult resolve(ResolveIncidentCommand command) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                command.projectId(), command.actingUserId(), ProjectPermission.MANAGE_INCIDENTS
        );
        support.ensureProjectActive(access);

        if (command.summary() == null || command.summary().isBlank()) {
            throw new InvalidResolutionException("Resolution summary must not be blank");
        }

        Incident incident = support.loadIncidentForMutation(
                command.projectId(), command.incidentId(), command.expectedVersion()
        );
        long currentVersion = incident.getVersion();
        Instant now = Instant.now(clock);
        IncidentStatus previousStatus;
        try {
            previousStatus = incident.resolve(command.summary(), now);
        } catch (InvalidIncidentTransitionException | IncidentAlreadyResolvedException ex) {
            metrics.recordTransitionFailure();
            throw ex;
        }
        Incident saved = support.saveMutationWithVersionCheck(incident, currentVersion);

        IncidentResponseCycle cycle = incidentRepository.findCurrentResponseCycle(saved.getId().value())
                .orElseGet(() -> incidentRepository.insertResponseCycle(new IncidentResponseCycle(
                        UUID.randomUUID(), saved.getId().value(), saved.getReopenCount() + 1,
                        saved.getCreatedAt(), saved.getAcknowledgedAt(), saved.getMitigatedAt(), null
                )));
        IncidentResponseCycle resolvedCycle = cycle.resolve(now);
        incidentRepository.updateResponseCycle(resolvedCycle);

        RootCauseStatus rcStatus = command.rootCauseStatus() != null ? command.rootCauseStatus() : RootCauseStatus.UNKNOWN;
        ResolutionCategory category = command.resolutionCategory() != null ? command.resolutionCategory() : ResolutionCategory.OTHER;
        String cleanSummary = IncidentTextSanitizer.sanitizeAndBound(command.summary(), config.maxDescriptionLength());

        incidentRepository.insertResolution(new IncidentResolution(
                UUID.randomUUID(),
                saved.getId().value(),
                resolvedCycle.id(),
                cleanSummary,
                IncidentTextSanitizer.sanitizeAndBound(command.rootCause(), config.maxDescriptionLength()),
                rcStatus,
                category,
                IncidentTextSanitizer.sanitizeAndBound(command.remediationActions(), config.maxDescriptionLength()),
                IncidentTextSanitizer.sanitizeAndBound(command.preventionRecommendations(), config.maxDescriptionLength()),
                command.followUpRequired(),
                command.actingUserId(),
                now
        ));

        Duration ttr = Duration.between(resolvedCycle.openedAt(), now).isNegative()
                ? Duration.ZERO
                : Duration.between(resolvedCycle.openedAt(), now);

        support.appendTimeline(
                saved.getId().value(),
                IncidentTimelineEventType.INCIDENT_RESOLVED,
                ActorType.USER,
                command.actingUserId(),
                previousStatus,
                IncidentStatus.RESOLVED,
                "Incident resolved (" + rcStatus + "): " + cleanSummary,
                Map.of("rootCauseStatus", rcStatus.name(), "category", category.name()),
                null,
                now,
                now
        );

        support.publishOutboxLifecycleEvent(
                "INCIDENT_RESOLVED",
                saved,
                null,
                previousStatus.name(),
                null,
                null,
                cleanSummary,
                null,
                now
        );

        support.recordAudit(
                command.actingUserId(), saved.getProjectId(), saved.getServiceId(),
                ResourceAuditAction.INCIDENT_RESOLVED, saved.getId().value(),
                Map.of("rootCauseStatus", rcStatus.name(), "cycleNumber", resolvedCycle.cycleNumber())
        );
        metrics.recordResolved(ttr);
        PostCommitCacheInvalidation.evictProjectScopeAfterCommit(cachePort, saved.getProjectId());
        return support.toResult(saved);
    }

    @Override
    @Transactional
    public IncidentResult reopen(
            UUID projectId,
            UUID incidentId,
            UUID actingUserId,
            String reason,
            Long expectedVersion
    ) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.MANAGE_INCIDENTS
        );
        support.ensureProjectActive(access);

        Incident incident = support.loadIncidentForMutation(projectId, incidentId, expectedVersion);
        long currentVersion = incident.getVersion();
        Instant now = Instant.now(clock);
        String cleanReason = IncidentTextSanitizer.sanitizeAndBound(reason, 1000);
        IncidentStatus previousStatus;
        try {
            previousStatus = incident.reopen(cleanReason, now);
        } catch (InvalidIncidentTransitionException | InvalidIncidentReopenException ex) {
            metrics.recordTransitionFailure();
            throw ex;
        }
        Incident saved = support.saveMutationWithVersionCheck(incident, currentVersion);

        int newCycleNumber = saved.getReopenCount() + 1;
        incidentRepository.insertResponseCycle(new IncidentResponseCycle(
                UUID.randomUUID(), incidentId, newCycleNumber, now, null, null, null
        ));

        support.appendTimeline(
                incidentId,
                IncidentTimelineEventType.INCIDENT_REOPENED,
                ActorType.USER,
                actingUserId,
                previousStatus,
                IncidentStatus.OPEN,
                "Incident reopened (cycle #" + newCycleNumber + "): " + cleanReason,
                Map.of("reopenCount", saved.getReopenCount(), "cycleNumber", newCycleNumber),
                null,
                now,
                now
        );

        support.publishOutboxLifecycleEvent(
                "INCIDENT_REOPENED",
                saved,
                null,
                previousStatus.name(),
                null,
                null,
                cleanReason,
                null,
                now
        );

        support.recordAudit(
                actingUserId, saved.getProjectId(), saved.getServiceId(),
                ResourceAuditAction.INCIDENT_REOPENED, incidentId,
                Map.of("reopenCount", saved.getReopenCount(), "cycleNumber", newCycleNumber)
        );
        metrics.recordReopened();
        PostCommitCacheInvalidation.evictProjectScopeAfterCommit(cachePort, saved.getProjectId());
        return support.toResult(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public IncidentStatisticsResult getStatistics(UUID projectId, UUID actingUserId, Instant from, Instant to) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_INCIDENTS);
        Instant end = to != null ? to : Instant.now(clock);
        Instant start = from != null ? from : end.minus(config.defaultReportingPeriodDays(), ChronoUnit.DAYS);
        if (start.isAfter(end)) {
            throw new InvalidIncidentInputException("from must not be after to");
        }
        if (Duration.between(start, end).toDays() > config.maxReportingPeriodDays()) {
            throw new InvalidIncidentInputException(
                    "Reporting period must not exceed " + config.maxReportingPeriodDays() + " days"
            );
        }
        if (cachePort != null) {
            Instant bucketStart = start.truncatedTo(ChronoUnit.MINUTES);
            Instant bucketEnd = end.truncatedTo(ChronoUnit.MINUTES);
            String key = CacheKeyBuilder.incidentStatistics(
                    projectId,
                    Map.of("from", bucketStart.toString(), "to", bucketEnd.toString()));
            return cachePort.getOrLoad(
                    key,
                    Duration.ofSeconds(45),
                    IncidentStatisticsResult.class,
                    () -> incidentRepository.computeStatistics(projectId, start, end));
        }
        return incidentRepository.computeStatistics(projectId, start, end);
    }

    private void attachInitialEvidenceRefs(
            Incident incident,
            List<EvidenceRef> refs,
            UUID actingUserId,
            Instant now
    ) {
        if (refs == null || refs.isEmpty()) {
            return;
        }
        int limit = Math.min(refs.size(), config.maxEvidencePerIncident());
        for (int i = 0; i < limit; i++) {
            EvidenceRef ref = refs.get(i);
            if (ref == null || ref.evidenceType() == null || ref.sourceResourceId() == null || ref.sourceResourceId().isBlank()) {
                continue;
            }
            String resourceId = ref.sourceResourceId().trim();
            String summary = IncidentTextSanitizer.sanitizeAndBound(ref.summary(), 500);
            Instant sourceTs = now;

            if (ref.evidenceType() == IncidentEvidenceType.LOG_EVENT) {
                UUID logUuid = parseUuidOrThrow(resourceId, "Invalid LOG_EVENT evidence UUID");
                SanitizedEvidenceLog logRow = logHistoryQueryPort.findSanitizedLog(incident.getProjectId(), logUuid)
                        .orElseThrow(() -> new InvalidIncidentInputException("Referenced log event not found in project"));
                summary = AutomaticIncidentCreationService.buildSanitizedLogSummary(logRow);
                sourceTs = logRow.occurredAt();
            } else if (ref.evidenceType() == IncidentEvidenceType.DETECTION_CANDIDATE) {
                UUID candUuid = parseUuidOrThrow(resourceId, "Invalid DETECTION_CANDIDATE evidence UUID");
                DetectionCandidateResult cand = detectionQueryPort.findCandidateById(incident.getProjectId(), candUuid)
                        .orElseThrow(() -> new InvalidIncidentInputException("Referenced detection candidate not found in project"));
                summary = IncidentTextSanitizer.sanitizeAndBound(cand.reason(), 500);
                sourceTs = cand.firstDetectedAt();
            }
            if (summary == null || summary.isBlank()) {
                summary = ref.evidenceType().name() + " reference " + resourceId;
            }
            evidenceRepository.saveIfAbsent(new IncidentEvidence(
                    UUID.randomUUID(), incident.getId().value(), ref.evidenceType(), resourceId, summary, sourceTs, actingUserId, now
            ));
        }
    }

    private UUID parseUuidOrThrow(String raw, String msg) {
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            throw new InvalidIncidentInputException(msg);
        }
    }
}
