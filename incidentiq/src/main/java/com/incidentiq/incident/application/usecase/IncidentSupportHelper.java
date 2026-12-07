package com.incidentiq.incident.application.usecase;

import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.incident.application.port.out.IncidentConfigPort;
import com.incidentiq.incident.application.port.out.IncidentEventPublisherPort;
import com.incidentiq.incident.application.port.out.IncidentEvidenceRepositoryPort;
import com.incidentiq.incident.application.port.out.IncidentMetricsPort;
import com.incidentiq.incident.application.port.out.IncidentRepositoryPort;
import com.incidentiq.incident.application.port.out.IncidentTimelineRepositoryPort;
import com.incidentiq.incident.application.result.IncidentResult;
import com.incidentiq.incident.application.result.IncidentResult.AssigneeSummary;
import com.incidentiq.incident.application.result.IncidentResult.DetectionSummary;
import com.incidentiq.incident.domain.event.IncidentLifecycleDomainEvent;
import com.incidentiq.incident.domain.exception.IncidentNotFoundException;
import com.incidentiq.incident.domain.exception.IncidentVersionConflictException;
import com.incidentiq.incident.domain.model.ActorType;
import com.incidentiq.incident.domain.model.Incident;
import com.incidentiq.incident.domain.model.IncidentStatus;
import com.incidentiq.incident.domain.model.IncidentTimelineEntry;
import com.incidentiq.incident.domain.model.IncidentTimelineEventType;
import com.incidentiq.project.application.result.ProjectAccessContext;
import com.incidentiq.project.domain.exception.ProjectArchivedException;
import com.incidentiq.project.domain.model.ProjectStatus;
import com.incidentiq.service.application.port.in.ServiceDirectoryPort;
import com.incidentiq.user.application.port.in.UserLookupPort;
import com.incidentiq.user.application.result.UserIdentityView;
import com.incidentiq.user.domain.model.UserId;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

@Component
public class IncidentSupportHelper {

    public static final UUID SYSTEM_ACTOR_ID = UUID.fromString("00000000-0000-0000-0000-000000000000");

    private final IncidentRepositoryPort incidentRepository;
    private final IncidentTimelineRepositoryPort timelineRepository;
    private final IncidentEvidenceRepositoryPort evidenceRepository;
    private final IncidentEventPublisherPort eventPublisher;
    private final IncidentMetricsPort metrics;
    private final ServiceDirectoryPort serviceDirectoryPort;
    private final UserLookupPort userLookupPort;
    private final RecordResourceAuditUseCase auditUseCase;

    public IncidentSupportHelper(
            IncidentRepositoryPort incidentRepository,
            IncidentTimelineRepositoryPort timelineRepository,
            IncidentEvidenceRepositoryPort evidenceRepository,
            IncidentEventPublisherPort eventPublisher,
            IncidentMetricsPort metrics,
            ServiceDirectoryPort serviceDirectoryPort,
            UserLookupPort userLookupPort,
            RecordResourceAuditUseCase auditUseCase
    ) {
        this.incidentRepository = incidentRepository;
        this.timelineRepository = timelineRepository;
        this.evidenceRepository = evidenceRepository;
        this.eventPublisher = eventPublisher;
        this.metrics = metrics;
        this.serviceDirectoryPort = serviceDirectoryPort;
        this.userLookupPort = userLookupPort;
        this.auditUseCase = auditUseCase;
    }

    public void ensureProjectActive(ProjectAccessContext access) {
        if (access.projectStatus() == ProjectStatus.ARCHIVED) {
            throw new ProjectArchivedException("Archived projects do not allow incident modifications");
        }
    }

    public Incident loadIncidentForMutation(UUID projectId, UUID incidentId, Long expectedVersion) {
        Incident incident = incidentRepository.findByIdAndProjectId(incidentId, projectId)
                .orElseThrow(() -> new IncidentNotFoundException("Incident not found"));
        if (expectedVersion != null && expectedVersion.longValue() != incident.getVersion()) {
            metrics.recordConcurrencyConflict();
            throw new IncidentVersionConflictException(
                    "Incident version mismatch: expected " + expectedVersion + " but was " + incident.getVersion()
            );
        }
        return incident;
    }

    public Incident saveMutationWithVersionCheck(Incident incident, long expectedVersion) {
        try {
            return incidentRepository.updateWithExpectedVersion(incident, expectedVersion);
        } catch (IncidentVersionConflictException ex) {
            metrics.recordConcurrencyConflict();
            throw ex;
        }
    }

    public void appendTimeline(
            UUID incidentId,
            IncidentTimelineEventType eventType,
            ActorType actorType,
            UUID actorId,
            IncidentStatus previousStatus,
            IncidentStatus newStatus,
            String summary,
            Map<String, Object> metadata,
            String dedupKey,
            Instant occurredAt,
            Instant recordedAt
    ) {
        timelineRepository.append(new IncidentTimelineEntry(
                UUID.randomUUID(),
                incidentId,
                eventType,
                actorType,
                actorId,
                previousStatus,
                newStatus,
                summary,
                metadata != null ? metadata : Map.of(),
                currentCorrelationId(),
                dedupKey,
                occurredAt != null ? occurredAt : recordedAt,
                recordedAt
        ));
    }

    public void publishOutboxLifecycleEvent(
            String eventType,
            Incident incident,
            String previousSeverity,
            String previousStatus,
            UUID previousAssignedTo,
            UUID targetIncidentId,
            String reason,
            UUID causationId,
            Instant occurredAt
    ) {
        eventPublisher.publishLifecycleEvent(new IncidentLifecycleDomainEvent(
                eventType,
                incident.getId().value(),
                incident.getIncidentReference(),
                incident.getProjectId(),
                incident.getServiceId(),
                incident.getEnvironment(),
                incident.getSeverity().name(),
                previousSeverity,
                incident.getStatus().name(),
                previousStatus,
                incident.getSource().name(),
                incident.getAssignedTo(),
                previousAssignedTo,
                incident.getPrimaryDetectionCandidateId(),
                incident.getPrimaryDetectionEpisodeId(),
                targetIncidentId,
                incident.getReopenCount(),
                reason,
                incident.getVersion(),
                currentCorrelationId(),
                causationId,
                occurredAt
        ));
    }

    public void recordAudit(
            UUID actingUserId,
            UUID projectId,
            UUID serviceId,
            ResourceAuditAction action,
            UUID resourceId,
            Map<String, Object> metadata
    ) {
        auditUseCase.record(
                actingUserId != null ? actingUserId : SYSTEM_ACTOR_ID,
                projectId,
                serviceId,
                action,
                "INCIDENT",
                resourceId,
                AuditOutcome.SUCCESS,
                metadata != null ? metadata : Map.of()
        );
    }

    public IncidentResult toResult(Incident incident) {
        String serviceName = serviceDirectoryPort
                .findServiceNamesByProjectId(incident.getProjectId(), List.of(incident.getServiceId()))
                .get(incident.getServiceId());
        AssigneeSummary assignee = null;
        if (incident.getAssignedTo() != null) {
            UserIdentityView user = userLookupPort.findIdentityById(UserId.of(incident.getAssignedTo())).orElse(null);
            String name = user != null ? formatDisplayName(user) : incident.getAssignedTo().toString();
            assignee = new AssigneeSummary(incident.getAssignedTo(), name);
        }
        int evidenceCount = evidenceRepository.countByIncidentId(incident.getId().value());
        return mapResult(incident, serviceName, assignee, evidenceCount);
    }

    public List<IncidentResult> toResultList(UUID projectId, List<Incident> incidents) {
        if (incidents.isEmpty()) {
            return List.of();
        }
        Collection<UUID> serviceIds = incidents.stream().map(Incident::getServiceId).distinct().toList();
        Map<UUID, String> serviceNames = serviceDirectoryPort.findServiceNamesByProjectId(projectId, serviceIds);

        List<UUID> assigneeIds = incidents.stream()
                .map(Incident::getAssignedTo)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<UUID, UserIdentityView> users = assigneeIds.isEmpty()
                ? Map.of()
                : userLookupPort.findIdentitiesByIds(assigneeIds);

        Map<UUID, AssigneeSummary> assignees = new HashMap<>();
        for (UUID uid : assigneeIds) {
            UserIdentityView view = users.get(uid);
            assignees.put(uid, new AssigneeSummary(uid, view != null ? formatDisplayName(view) : uid.toString()));
        }

        List<UUID> incidentIds = incidents.stream().map(i -> i.getId().value()).toList();
        Map<UUID, Integer> evidenceCounts = evidenceRepository.countByIncidentIds(incidentIds);

        return incidents.stream()
                .map(inc -> mapResult(
                        inc,
                        serviceNames.get(inc.getServiceId()),
                        inc.getAssignedTo() != null ? assignees.get(inc.getAssignedTo()) : null,
                        evidenceCounts.getOrDefault(inc.getId().value(), 0)
                ))
                .toList();
    }

    private IncidentResult mapResult(
            Incident inc,
            String serviceName,
            AssigneeSummary assignee,
            int evidenceCount
    ) {
        DetectionSummary detection = inc.getPrimaryDetectionCandidateId() == null ? null : new DetectionSummary(
                inc.getPrimaryDetectionCandidateId(),
                inc.getPrimaryDetectionEpisodeId(),
                inc.getDetectionRuleId(),
                inc.getDetectionRuleType(),
                inc.getFingerprint(),
                inc.getDetectionObservedValue(),
                inc.getDetectionThreshold(),
                inc.getDetectionWindowSeconds(),
                inc.getDetectionRecoveredAt(),
                inc.getDetectionRecoveryReason()
        );
        return new IncidentResult(
                inc.getId().value(),
                inc.getIncidentReference(),
                inc.getProjectId(),
                inc.getServiceId(),
                serviceName,
                inc.getEnvironment(),
                inc.getTitle(),
                inc.getDescription(),
                inc.getSource(),
                inc.getStatus(),
                inc.getSeverity(),
                inc.getOriginalSeverity(),
                assignee,
                detection,
                inc.getInvestigationSummary(),
                inc.getSuspectedCause(),
                inc.getMitigationSummary(),
                inc.getMergedIntoIncidentId(),
                evidenceCount,
                inc.getFirstObservedAt(),
                inc.getCreatedAt(),
                inc.getAcknowledgedAt(),
                inc.getInvestigationStartedAt(),
                inc.getMitigatedAt(),
                inc.getResolvedAt(),
                inc.getLastActivityAt(),
                inc.getReopenCount(),
                inc.getCreatedBy(),
                inc.getUpdatedAt(),
                inc.getVersion()
        );
    }

    public static String formatDisplayName(UserIdentityView user) {
        String full = (safe(user.firstName()) + " " + safe(user.lastName())).trim();
        return full.isEmpty() ? user.email() : full;
    }

    private static String safe(String val) {
        return val == null ? "" : val.trim();
    }

    public String currentCorrelationId() {
        return MDC.get("correlationId");
    }
}
