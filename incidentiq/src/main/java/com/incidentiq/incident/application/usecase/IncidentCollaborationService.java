package com.incidentiq.incident.application.usecase;

import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.detection.application.port.in.DetectionQueryPort;
import com.incidentiq.detection.application.result.DetectionCandidateResult;
import com.incidentiq.incident.application.command.SavePostmortemCommand;
import com.incidentiq.incident.application.port.in.IncidentAiContextQueryPort;
import com.incidentiq.incident.application.port.in.IncidentCollaborationUseCase;
import com.incidentiq.incident.application.port.out.IncidentCommentRepositoryPort;
import com.incidentiq.incident.application.port.out.IncidentConfigPort;
import com.incidentiq.incident.application.port.out.IncidentEvidenceRepositoryPort;
import com.incidentiq.incident.application.port.out.IncidentMetricsPort;
import com.incidentiq.incident.application.port.out.IncidentPostmortemRepositoryPort;
import com.incidentiq.incident.application.port.out.IncidentRelationshipRepositoryPort;
import com.incidentiq.incident.application.port.out.IncidentRepositoryPort;
import com.incidentiq.incident.application.port.out.IncidentTimelineRepositoryPort;
import com.incidentiq.incident.application.result.IncidentAiContext;
import com.incidentiq.incident.application.result.IncidentResult;
import com.incidentiq.incident.application.usecase.IncidentCursorCodec.CursorPoint;
import com.incidentiq.incident.domain.exception.IncidentAccessDeniedException;
import com.incidentiq.incident.domain.exception.IncidentCommentNotFoundException;
import com.incidentiq.incident.domain.exception.IncidentEvidenceNotFoundException;
import com.incidentiq.incident.domain.exception.IncidentNotFoundException;
import com.incidentiq.incident.domain.exception.IncidentVersionConflictException;
import com.incidentiq.incident.domain.exception.InvalidIncidentInputException;
import com.incidentiq.incident.domain.exception.InvalidIncidentMergeException;
import com.incidentiq.incident.domain.exception.InvalidIncidentTransitionException;
import com.incidentiq.incident.domain.model.ActorType;
import com.incidentiq.incident.domain.model.Incident;
import com.incidentiq.incident.domain.model.IncidentAssignment;
import com.incidentiq.incident.domain.model.IncidentComment;
import com.incidentiq.incident.domain.model.IncidentCommentType;
import com.incidentiq.incident.domain.model.IncidentDetectionLink;
import com.incidentiq.incident.domain.model.IncidentEvidence;
import com.incidentiq.incident.domain.model.IncidentEvidenceType;
import com.incidentiq.incident.domain.model.IncidentPostmortem;
import com.incidentiq.incident.domain.model.IncidentRelationship;
import com.incidentiq.incident.domain.model.IncidentRelationshipType;
import com.incidentiq.incident.domain.model.IncidentResolution;
import com.incidentiq.incident.domain.model.IncidentResponseCycle;
import com.incidentiq.incident.domain.model.IncidentStatus;
import com.incidentiq.incident.domain.model.IncidentTimelineEntry;
import com.incidentiq.incident.domain.model.IncidentTimelineEventType;
import com.incidentiq.incident.domain.model.PostmortemStatus;
import com.incidentiq.incident.domain.service.IncidentTextSanitizer;
import com.incidentiq.ingestion.application.port.in.LogHistoryQueryPort;
import com.incidentiq.ingestion.application.port.in.LogHistoryQueryPort.SanitizedEvidenceLog;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.application.result.ProjectAccessContext;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.service.application.port.in.ServiceDirectoryPort;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IncidentCollaborationService implements
        IncidentCollaborationUseCase,
        IncidentAiContextQueryPort {

    private final ProjectAccessPort projectAccessPort;
    private final ServiceDirectoryPort serviceDirectoryPort;
    private final LogHistoryQueryPort logHistoryQueryPort;
    private final DetectionQueryPort detectionQueryPort;
    private final IncidentRepositoryPort incidentRepository;
    private final IncidentTimelineRepositoryPort timelineRepository;
    private final IncidentCommentRepositoryPort commentRepository;
    private final IncidentEvidenceRepositoryPort evidenceRepository;
    private final IncidentPostmortemRepositoryPort postmortemRepository;
    private final IncidentRelationshipRepositoryPort relationshipRepository;
    private final IncidentConfigPort config;
    private final IncidentMetricsPort metrics;
    private final IncidentSupportHelper support;
    private final Clock clock;

    public IncidentCollaborationService(
            ProjectAccessPort projectAccessPort,
            ServiceDirectoryPort serviceDirectoryPort,
            LogHistoryQueryPort logHistoryQueryPort,
            DetectionQueryPort detectionQueryPort,
            IncidentRepositoryPort incidentRepository,
            IncidentTimelineRepositoryPort timelineRepository,
            IncidentCommentRepositoryPort commentRepository,
            IncidentEvidenceRepositoryPort evidenceRepository,
            IncidentPostmortemRepositoryPort postmortemRepository,
            IncidentRelationshipRepositoryPort relationshipRepository,
            IncidentConfigPort config,
            IncidentMetricsPort metrics,
            IncidentSupportHelper support,
            Clock clock
    ) {
        this.projectAccessPort = projectAccessPort;
        this.serviceDirectoryPort = serviceDirectoryPort;
        this.logHistoryQueryPort = logHistoryQueryPort;
        this.detectionQueryPort = detectionQueryPort;
        this.incidentRepository = incidentRepository;
        this.timelineRepository = timelineRepository;
        this.commentRepository = commentRepository;
        this.evidenceRepository = evidenceRepository;
        this.postmortemRepository = postmortemRepository;
        this.relationshipRepository = relationshipRepository;
        this.config = config;
        this.metrics = metrics;
        this.support = support;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public TimelineCursorPage listTimeline(
            UUID projectId, UUID incidentId, UUID actingUserId, String cursor, int page, int size
    ) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_INCIDENTS);
        ensureIncidentExistsInProject(projectId, incidentId);
        int boundedSize = boundSize(size);
        long total = timelineRepository.countByIncidentId(incidentId);

        if (cursor != null && !cursor.isBlank()) {
            CursorPoint point = IncidentCursorCodec.decode(cursor);
            List<IncidentTimelineEntry> fetched = timelineRepository.findByIncidentId(
                    incidentId, point.timestamp(), point.id(), boundedSize + 1
            );
            boolean hasMore = fetched.size() > boundedSize;
            List<IncidentTimelineEntry> items = hasMore ? fetched.subList(0, boundedSize) : fetched;
            String nextCursor = (hasMore && !items.isEmpty())
                    ? IncidentCursorCodec.encode(items.getLast().occurredAt(), items.getLast().id())
                    : null;
            return new TimelineCursorPage(items, total, nextCursor, hasMore);
        }

        List<IncidentTimelineEntry> items = timelineRepository.findByIncidentIdPaged(incidentId, Math.max(0, page), boundedSize);
        boolean hasMore = ((long) (Math.max(0, page) + 1) * boundedSize) < total;
        String nextCursor = (hasMore && !items.isEmpty())
                ? IncidentCursorCodec.encode(items.getLast().occurredAt(), items.getLast().id())
                : null;
        return new TimelineCursorPage(items, total, nextCursor, hasMore);
    }

    @Override
    @Transactional(readOnly = true)
    public List<IncidentAssignment> listAssignments(UUID projectId, UUID incidentId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_INCIDENTS);
        ensureIncidentExistsInProject(projectId, incidentId);
        return incidentRepository.findAssignmentHistory(incidentId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<IncidentRelationship> listRelationships(UUID projectId, UUID incidentId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_INCIDENTS);
        ensureIncidentExistsInProject(projectId, incidentId);
        return relationshipRepository.findByIncidentId(incidentId);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<IncidentComment> listComments(
            UUID projectId, UUID incidentId, UUID actingUserId, int page, int size
    ) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_INCIDENTS);
        ensureIncidentExistsInProject(projectId, incidentId);
        int boundedSize = boundSize(size);
        int safePage = Math.max(0, page);
        List<IncidentComment> content = commentRepository.findByIncidentId(incidentId, safePage, boundedSize);
        long total = commentRepository.countByIncidentId(incidentId);
        int totalPages = (int) Math.ceil(total / (double) boundedSize);
        return new PagedResponse<>(content, safePage, boundedSize, total, totalPages, safePage == 0, safePage + 1 >= totalPages);
    }

    @Override
    @Transactional
    public IncidentComment addComment(
            UUID projectId, UUID incidentId, UUID actingUserId, IncidentCommentType commentType, String content
    ) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.MANAGE_INCIDENTS
        );
        support.ensureProjectActive(access);

        Incident incident = incidentRepository.findByIdAndProjectId(incidentId, projectId)
                .orElseThrow(() -> new IncidentNotFoundException("Incident not found"));
        if (incident.getStatus() == IncidentStatus.MERGED) {
            throw new InvalidIncidentInputException("Cannot add comments to a MERGED incident");
        }
        String sanitized = IncidentTextSanitizer.sanitizeAndBound(content, config.maxCommentLength());
        if (sanitized == null || sanitized.isBlank()) {
            throw new InvalidIncidentInputException("Comment content must not be blank");
        }

        Instant now = Instant.now(clock);
        IncidentCommentType resolvedType = commentType != null ? commentType : IncidentCommentType.COMMENT;
        IncidentComment saved = commentRepository.saveNew(new IncidentComment(
                UUID.randomUUID(), incidentId, actingUserId, resolvedType, sanitized, false, now, null, null, 0L
        ));

        support.appendTimeline(
                incidentId,
                IncidentTimelineEventType.COMMENT_ADDED,
                ActorType.USER,
                actingUserId,
                incident.getStatus(),
                incident.getStatus(),
                resolvedType.name() + " added: " + IncidentTextSanitizer.sanitizeAndBound(sanitized, 200),
                Map.of("commentId", saved.id().toString(), "commentType", resolvedType.name()),
                null,
                now,
                now
        );

        support.recordAudit(
                actingUserId, projectId, incident.getServiceId(),
                ResourceAuditAction.INCIDENT_COMMENT_ADDED, saved.id(),
                Map.of("incidentId", incidentId.toString(), "commentType", resolvedType.name())
        );
        return saved;
    }

    @Override
    @Transactional
    public IncidentComment editComment(
            UUID projectId, UUID incidentId, UUID commentId, UUID actingUserId, String content, Long expectedVersion
    ) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.MANAGE_INCIDENTS
        );
        support.ensureProjectActive(access);
        Incident incident = ensureIncidentExistsInProject(projectId, incidentId);

        IncidentComment existing = commentRepository.findByIdAndIncidentId(commentId, incidentId)
                .orElseThrow(() -> new IncidentCommentNotFoundException("Incident comment not found"));
        if (existing.isDeleted()) {
            throw new InvalidIncidentInputException("Redacted comment cannot be edited");
        }
        if (!existing.authorId().equals(actingUserId)
                && access.memberRole() != ProjectRole.OWNER
                && access.memberRole() != ProjectRole.MAINTAINER) {
            throw new IncidentAccessDeniedException("Only the comment author or OWNER/MAINTAINER may edit comments");
        }
        if (expectedVersion != null && !expectedVersion.equals(existing.version())) {
            throw new IncidentVersionConflictException("Comment version conflict");
        }
        String sanitized = IncidentTextSanitizer.sanitizeAndBound(content, config.maxCommentLength());
        if (sanitized == null || sanitized.isBlank()) {
            throw new InvalidIncidentInputException("Comment content must not be blank");
        }

        Instant now = Instant.now(clock);
        IncidentComment updated = commentRepository.update(new IncidentComment(
                existing.id(), incidentId, existing.authorId(), existing.commentType(),
                sanitized, true, existing.createdAt(), now, null, existing.version()
        ));

        support.recordAudit(
                actingUserId, projectId, incident.getServiceId(),
                ResourceAuditAction.INCIDENT_COMMENT_EDITED, commentId,
                Map.of("incidentId", incidentId.toString())
        );
        return updated;
    }

    @Override
    @Transactional
    public IncidentComment redactComment(UUID projectId, UUID incidentId, UUID commentId, UUID actingUserId) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.MANAGE_INCIDENTS
        );
        support.ensureProjectActive(access);
        Incident incident = ensureIncidentExistsInProject(projectId, incidentId);

        IncidentComment existing = commentRepository.findByIdAndIncidentId(commentId, incidentId)
                .orElseThrow(() -> new IncidentCommentNotFoundException("Incident comment not found"));
        if (!existing.authorId().equals(actingUserId)
                && access.memberRole() != ProjectRole.OWNER
                && access.memberRole() != ProjectRole.MAINTAINER) {
            throw new IncidentAccessDeniedException("Only the comment author or OWNER/MAINTAINER may redact comments");
        }
        Instant now = Instant.now(clock);
        IncidentComment updated = commentRepository.update(new IncidentComment(
                existing.id(), incidentId, existing.authorId(), existing.commentType(),
                "[REDACTED]", true, existing.createdAt(), now, now, existing.version()
        ));

        support.recordAudit(
                actingUserId, projectId, incident.getServiceId(),
                ResourceAuditAction.INCIDENT_COMMENT_REDACTED, commentId,
                Map.of("incidentId", incidentId.toString())
        );
        return updated;
    }

    @Override
    @Transactional(readOnly = true)
    public List<IncidentEvidence> listEvidence(
            UUID projectId, UUID incidentId, UUID actingUserId, int page, int size
    ) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_INCIDENTS);
        ensureIncidentExistsInProject(projectId, incidentId);
        return evidenceRepository.findByIncidentId(incidentId, Math.max(0, page), boundSize(size));
    }

    @Override
    @Transactional
    public IncidentEvidence attachEvidence(
            UUID projectId,
            UUID incidentId,
            UUID actingUserId,
            IncidentEvidenceType evidenceType,
            String sourceResourceId,
            String summary,
            Instant sourceTimestamp
    ) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.MANAGE_INCIDENTS
        );
        support.ensureProjectActive(access);

        Incident incident = ensureIncidentExistsInProject(projectId, incidentId);
        if (incident.getStatus() == IncidentStatus.MERGED) {
            throw new InvalidIncidentInputException("Cannot attach evidence to a MERGED incident");
        }
        if (evidenceType == null) {
            throw new InvalidIncidentInputException("evidenceType is required");
        }
        if (sourceResourceId == null || sourceResourceId.isBlank() || sourceResourceId.trim().length() > 128) {
            throw new InvalidIncidentInputException("sourceResourceId must be 1-128 characters");
        }
        String trimmedResourceId = sourceResourceId.trim();
        if (evidenceRepository.countByIncidentId(incidentId) >= config.maxEvidencePerIncident()) {
            throw new InvalidIncidentInputException(
                    "Incident evidence limit (" + config.maxEvidencePerIncident() + ") reached"
            );
        }

        Instant now = Instant.now(clock);
        Instant resolvedSourceTimestamp = sourceTimestamp != null ? sourceTimestamp : now;
        String resolvedSummary = IncidentTextSanitizer.sanitizeAndBound(summary, 500);

        if (evidenceType == IncidentEvidenceType.LOG_EVENT) {
            UUID logId = parseUuid(trimmedResourceId, "LOG_EVENT sourceResourceId must be a valid UUID");
            SanitizedEvidenceLog logRow = logHistoryQueryPort.findSanitizedLog(projectId, logId)
                    .orElseThrow(() -> new IncidentEvidenceNotFoundException("Log event not found in project"));
            if (!incident.getServiceId().equals(logRow.serviceId())
                    || !incident.getEnvironment().equalsIgnoreCase(logRow.environment())) {
                throw new InvalidIncidentInputException(
                        "Log evidence service/environment does not match incident service/environment"
                );
            }
            resolvedSummary = AutomaticIncidentCreationService.buildSanitizedLogSummary(logRow);
            resolvedSourceTimestamp = logRow.occurredAt();
        } else if (evidenceType == IncidentEvidenceType.DETECTION_CANDIDATE) {
            UUID candidateId = parseUuid(trimmedResourceId, "DETECTION_CANDIDATE sourceResourceId must be a valid UUID");
            DetectionCandidateResult cand = detectionQueryPort.findCandidateById(projectId, candidateId)
                    .orElseThrow(() -> new IncidentEvidenceNotFoundException("Detection candidate not found in project"));
            if (!incident.getServiceId().equals(cand.serviceId())
                    || !incident.getEnvironment().equalsIgnoreCase(cand.environment())) {
                throw new InvalidIncidentInputException(
                        "Detection candidate service/environment does not match incident service/environment"
                );
            }
            resolvedSummary = IncidentTextSanitizer.sanitizeAndBound(cand.reason(), 500);
            resolvedSourceTimestamp = cand.firstDetectedAt();
        } else if (resolvedSummary == null || resolvedSummary.isBlank()) {
            throw new InvalidIncidentInputException("summary is required for " + evidenceType + " evidence");
        }

        IncidentEvidence evidence = new IncidentEvidence(
                UUID.randomUUID(),
                incidentId,
                evidenceType,
                trimmedResourceId,
                resolvedSummary,
                resolvedSourceTimestamp,
                actingUserId,
                now
        );
        boolean inserted = evidenceRepository.saveIfAbsent(evidence);
        if (inserted) {
            support.appendTimeline(
                    incidentId,
                    IncidentTimelineEventType.EVIDENCE_ATTACHED,
                    ActorType.USER,
                    actingUserId,
                    incident.getStatus(),
                    incident.getStatus(),
                    evidenceType.name() + " evidence attached (" + trimmedResourceId + ")",
                    Map.of("evidenceType", evidenceType.name(), "sourceResourceId", trimmedResourceId),
                    null,
                    now,
                    now
            );
            support.recordAudit(
                    actingUserId, projectId, incident.getServiceId(),
                    ResourceAuditAction.INCIDENT_EVIDENCE_ATTACHED, incidentId,
                    Map.of("evidenceType", evidenceType.name(), "sourceResourceId", trimmedResourceId)
            );
        }
        return evidence;
    }

    @Override
    @Transactional(readOnly = true)
    public List<IncidentResolution> listResolutions(UUID projectId, UUID incidentId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_INCIDENTS);
        ensureIncidentExistsInProject(projectId, incidentId);
        return incidentRepository.findResolutionsByIncidentId(incidentId);
    }

    @Override
    @Transactional(readOnly = true)
    public PostmortemReportResult getPostmortem(UUID projectId, UUID incidentId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_INCIDENTS);
        Incident incident = ensureIncidentExistsInProject(projectId, incidentId);
        IncidentPostmortem pm = postmortemRepository.findByIncidentId(incidentId)
                .orElseThrow(() -> new IncidentNotFoundException("Postmortem not found for incident"));
        List<IncidentTimelineEntry> timeline = timelineRepository.findByIncidentIdPaged(incidentId, 0, config.maxPageSize());
        return PostmortemReportResult.from(pm, incident, timeline);
    }

    @Override
    @Transactional
    public PostmortemReportResult savePostmortem(SavePostmortemCommand command) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                command.projectId(), command.actingUserId(), ProjectPermission.MANAGE_INCIDENTS
        );
        support.ensureProjectActive(access);
        Incident incident = ensureIncidentExistsInProject(command.projectId(), command.incidentId());

        String summary = IncidentTextSanitizer.sanitizeAndBound(command.summary(), config.maxDescriptionLength());
        if (summary == null || summary.isBlank()) {
            throw new InvalidIncidentInputException("Postmortem summary must not be blank");
        }
        PostmortemStatus targetStatus = command.status() != null ? command.status() : PostmortemStatus.DRAFT;
        List<String> cleanActions = command.preventiveActions() == null
                ? List.of()
                : command.preventiveActions().stream()
                .filter(s -> s != null && !s.isBlank())
                .limit(25)
                .map(s -> IncidentTextSanitizer.sanitizeAndBound(s, 500))
                .toList();

        Instant now = Instant.now(clock);
        UUID cycleId = incidentRepository.findCurrentResponseCycle(command.incidentId())
                .map(IncidentResponseCycle::id)
                .orElse(null);

        IncidentPostmortem existing = postmortemRepository.findByIncidentId(command.incidentId()).orElse(null);
        IncidentPostmortem saved;
        boolean created = existing == null;
        if (created) {
            IncidentPostmortem createdModel = new IncidentPostmortem(
                    UUID.randomUUID(),
                    command.incidentId(),
                    cycleId,
                    summary,
                    IncidentTextSanitizer.sanitizeAndBound(command.impactDescription(), config.maxDescriptionLength()),
                    IncidentTextSanitizer.sanitizeAndBound(command.rootCause(), config.maxDescriptionLength()),
                    IncidentTextSanitizer.sanitizeAndBound(command.contributingFactors(), config.maxDescriptionLength()),
                    IncidentTextSanitizer.sanitizeAndBound(command.detectionEffectiveness(), config.maxDescriptionLength()),
                    IncidentTextSanitizer.sanitizeAndBound(command.mitigationActions(), config.maxDescriptionLength()),
                    IncidentTextSanitizer.sanitizeAndBound(command.resolutionActions(), config.maxDescriptionLength()),
                    IncidentTextSanitizer.sanitizeAndBound(command.lessonsLearned(), config.maxDescriptionLength()),
                    cleanActions,
                    command.followUpOwner(),
                    command.followUpDueDate(),
                    targetStatus,
                    command.actingUserId(),
                    command.actingUserId(),
                    now,
                    now,
                    0L
            );
            saved = postmortemRepository.saveNew(createdModel);
        } else {
            if (command.expectedVersion() != null && !command.expectedVersion().equals(existing.version())) {
                metrics.recordConcurrencyConflict();
                throw new IncidentVersionConflictException("Postmortem version conflict");
            }
            IncidentPostmortem updated = existing.update(
                    cycleId,
                    summary,
                    IncidentTextSanitizer.sanitizeAndBound(command.impactDescription(), config.maxDescriptionLength()),
                    IncidentTextSanitizer.sanitizeAndBound(command.rootCause(), config.maxDescriptionLength()),
                    IncidentTextSanitizer.sanitizeAndBound(command.contributingFactors(), config.maxDescriptionLength()),
                    IncidentTextSanitizer.sanitizeAndBound(command.detectionEffectiveness(), config.maxDescriptionLength()),
                    IncidentTextSanitizer.sanitizeAndBound(command.mitigationActions(), config.maxDescriptionLength()),
                    IncidentTextSanitizer.sanitizeAndBound(command.resolutionActions(), config.maxDescriptionLength()),
                    IncidentTextSanitizer.sanitizeAndBound(command.lessonsLearned(), config.maxDescriptionLength()),
                    cleanActions,
                    command.followUpOwner(),
                    command.followUpDueDate(),
                    targetStatus,
                    command.actingUserId(),
                    now
            );
            saved = postmortemRepository.update(updated, existing.version());
        }

        IncidentTimelineEventType eventType = created
                ? IncidentTimelineEventType.POSTMORTEM_CREATED
                : (saved.status() == PostmortemStatus.FINALIZED
                ? IncidentTimelineEventType.POSTMORTEM_FINALIZED
                : IncidentTimelineEventType.POSTMORTEM_UPDATED);

        support.appendTimeline(
                command.incidentId(),
                eventType,
                ActorType.USER,
                command.actingUserId(),
                incident.getStatus(),
                incident.getStatus(),
                "Postmortem " + saved.status() + " saved",
                Map.of("postmortemId", saved.id().toString(), "status", saved.status().name()),
                null,
                now,
                now
        );

        support.recordAudit(
                command.actingUserId(), command.projectId(), incident.getServiceId(),
                ResourceAuditAction.INCIDENT_POSTMORTEM_SAVED, saved.id(),
                Map.of("incidentId", command.incidentId().toString(), "status", saved.status().name())
        );
        List<IncidentTimelineEntry> timeline = timelineRepository.findByIncidentIdPaged(
                command.incidentId(), 0, config.maxPageSize()
        );
        return PostmortemReportResult.from(saved, incident, timeline);
    }

    @Override
    @Transactional
    public IncidentRelationship linkIncidents(
            UUID projectId,
            UUID sourceIncidentId,
            UUID targetIncidentId,
            UUID actingUserId,
            IncidentRelationshipType relationshipType,
            String reason
    ) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.MANAGE_INCIDENTS
        );
        support.ensureProjectActive(access);
        if (sourceIncidentId.equals(targetIncidentId)) {
            throw new InvalidIncidentInputException("Cannot link an incident to itself");
        }
        Incident source = ensureIncidentExistsInProject(projectId, sourceIncidentId);
        Incident target = ensureIncidentExistsInProject(projectId, targetIncidentId);

        Instant now = Instant.now(clock);
        String cleanReason = IncidentTextSanitizer.sanitizeAndBound(reason, 1000);
        IncidentRelationship rel = new IncidentRelationship(
                sourceIncidentId, targetIncidentId, relationshipType, cleanReason, actingUserId, now
        );
        if (relationshipRepository.saveIfAbsent(rel)) {
            support.appendTimeline(
                    sourceIncidentId,
                    IncidentTimelineEventType.INCIDENT_LINKED,
                    ActorType.USER,
                    actingUserId,
                    source.getStatus(),
                    source.getStatus(),
                    "Linked as " + relationshipType + " -> " + target.getIncidentReference(),
                    Map.of("targetIncidentId", targetIncidentId.toString(), "relationshipType", relationshipType.name()),
                    null,
                    now,
                    now
            );
            support.recordAudit(
                    actingUserId, projectId, source.getServiceId(),
                    ResourceAuditAction.INCIDENT_LINKED, sourceIncidentId,
                    Map.of("targetIncidentId", targetIncidentId.toString(), "relationshipType", relationshipType.name())
            );
        }
        return rel;
    }

    @Override
    @Transactional
    public IncidentResult mergeIncidents(
            UUID projectId,
            UUID sourceIncidentId,
            UUID targetIncidentId,
            UUID actingUserId,
            String reason,
            Long expectedVersion
    ) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.MERGE_INCIDENTS
        );
        support.ensureProjectActive(access);

        if (sourceIncidentId.equals(targetIncidentId)) {
            throw new InvalidIncidentMergeException("Cannot merge an incident into itself");
        }

        // Deterministic UUID-ordered FOR UPDATE locking prevents merge deadlocks
        List<Incident> locked = incidentRepository.findTwoLockedOrderedById(projectId, sourceIncidentId, targetIncidentId);
        Incident source = locked.stream().filter(i -> i.getId().value().equals(sourceIncidentId)).findFirst()
                .orElseThrow(() -> new IncidentNotFoundException("Source incident not found"));
        Incident target = locked.stream().filter(i -> i.getId().value().equals(targetIncidentId)).findFirst()
                .orElseThrow(() -> new IncidentNotFoundException("Target incident not found"));

        if (expectedVersion != null && !expectedVersion.equals(source.getVersion())) {
            metrics.recordConcurrencyConflict();
            throw new IncidentVersionConflictException("Source incident version mismatch");
        }
        if (!source.getEnvironment().equalsIgnoreCase(target.getEnvironment())) {
            throw new InvalidIncidentMergeException("Cannot merge incidents across different environments");
        }
        if (target.getStatus() == IncidentStatus.MERGED || target.getMergedIntoIncidentId() != null) {
            throw new InvalidIncidentMergeException("Target incident is already merged; circular or chained merges are disallowed");
        }

        long sourceVersion = source.getVersion();
        Instant now = Instant.now(clock);
        String cleanReason = IncidentTextSanitizer.sanitizeAndBound(reason, 1000);
        if (cleanReason == null || cleanReason.isBlank()) {
            cleanReason = "Merged into " + target.getIncidentReference();
        }

        IncidentStatus previousStatus;
        try {
            previousStatus = source.markMerged(targetIncidentId, now);
        } catch (InvalidIncidentTransitionException | InvalidIncidentMergeException ex) {
            metrics.recordTransitionFailure();
            throw ex;
        }
        Incident savedSource = support.saveMutationWithVersionCheck(source, sourceVersion);

        incidentRepository.transferDetectionLinks(sourceIncidentId, targetIncidentId);
        evidenceRepository.transferEvidenceToTarget(sourceIncidentId, targetIncidentId);
        relationshipRepository.saveIfAbsent(new IncidentRelationship(
                sourceIncidentId, targetIncidentId, IncidentRelationshipType.DUPLICATE_OF, cleanReason, actingUserId, now
        ));

        support.appendTimeline(
                sourceIncidentId,
                IncidentTimelineEventType.INCIDENT_MERGED,
                ActorType.USER,
                actingUserId,
                previousStatus,
                IncidentStatus.MERGED,
                "Merged into " + target.getIncidentReference() + ": " + cleanReason,
                Map.of("targetIncidentId", targetIncidentId.toString(), "targetReference", target.getIncidentReference()),
                null,
                now,
                now
        );

        support.appendTimeline(
                targetIncidentId,
                IncidentTimelineEventType.INCIDENT_MERGED,
                ActorType.USER,
                actingUserId,
                target.getStatus(),
                target.getStatus(),
                "Merged incident " + source.getIncidentReference() + " into this incident: " + cleanReason,
                Map.of("sourceIncidentId", sourceIncidentId.toString(), "sourceReference", source.getIncidentReference()),
                null,
                now,
                now
        );

        support.publishOutboxLifecycleEvent(
                "INCIDENT_MERGED",
                savedSource,
                null,
                previousStatus.name(),
                null,
                targetIncidentId,
                cleanReason,
                null,
                now
        );

        support.recordAudit(
                actingUserId, projectId, savedSource.getServiceId(),
                ResourceAuditAction.INCIDENT_MERGED, sourceIncidentId,
                Map.of("targetIncidentId", targetIncidentId.toString())
        );
        metrics.recordMerged();
        return support.toResult(savedSource);
    }

    @Override
    @Transactional(readOnly = true)
    public IncidentAiContext getAiContext(UUID projectId, UUID incidentId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_INCIDENTS);
        return buildAiContext(projectId, incidentId);
    }

    @Override
    @Transactional(readOnly = true)
    public IncidentAiContext getAiContextForSystem(UUID projectId, UUID incidentId) {
        return buildAiContext(projectId, incidentId);
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Optional<IncidentAiContextQueryPort.PostmortemSnapshot> findPostmortemForSystem(UUID projectId, UUID incidentId) {
        ensureIncidentExistsInProject(projectId, incidentId);
        return postmortemRepository.findByIncidentId(incidentId)
                .map(pm -> new IncidentAiContextQueryPort.PostmortemSnapshot(
                        pm.id(),
                        pm.incidentId(),
                        pm.summary(),
                        pm.impactDescription(),
                        pm.rootCause(),
                        pm.contributingFactors(),
                        pm.detectionEffectiveness(),
                        pm.mitigationActions(),
                        pm.resolutionActions(),
                        pm.lessonsLearned(),
                        pm.preventiveActions(),
                        pm.status().name(),
                        pm.updatedAt()
                ));
    }

    private IncidentAiContext buildAiContext(UUID projectId, UUID incidentId) {
        Incident inc = ensureIncidentExistsInProject(projectId, incidentId);

        String serviceName = serviceDirectoryPort
                .findServiceNamesByProjectId(projectId, List.of(inc.getServiceId()))
                .get(inc.getServiceId());
        String detectionReason = null;
        if (inc.getPrimaryDetectionCandidateId() != null) {
            detectionReason = detectionQueryPort.findCandidateById(projectId, inc.getPrimaryDetectionCandidateId())
                    .map(DetectionCandidateResult::reason)
                    .orElse(null);
        }

        IncidentAiContext.DetectionContext detectionCtx = inc.getPrimaryDetectionCandidateId() == null ? null :
                new IncidentAiContext.DetectionContext(
                        inc.getPrimaryDetectionCandidateId(),
                        inc.getPrimaryDetectionEpisodeId(),
                        inc.getDetectionRuleId(),
                        inc.getDetectionRuleType(),
                        inc.getFingerprint(),
                        detectionReason,
                        inc.getDetectionObservedValue(),
                        inc.getDetectionThreshold(),
                        inc.getDetectionWindowSeconds(),
                        inc.getDetectionRecoveredAt(),
                        inc.getDetectionRecoveryReason()
                );

        List<IncidentAiContext.EvidenceItem> evidence = evidenceRepository.findByIncidentId(
                        incidentId, 0, config.maxEvidencePerIncident()
                ).stream()
                .map(e -> new IncidentAiContext.EvidenceItem(
                        e.id(), e.evidenceType(), e.sourceResourceId(), e.sanitizedSummary(), e.sourceTimestamp()
                ))
                .toList();

        List<IncidentAiContext.TimelineItem> timeline = timelineRepository.findByIncidentIdPaged(incidentId, 0, 100)
                .stream()
                .map(t -> new IncidentAiContext.TimelineItem(t.id(), t.eventType(), t.summary(), t.occurredAt()))
                .toList();

        List<IncidentAiContext.NoteItem> notes = commentRepository.findByIncidentId(incidentId, 0, 50)
                .stream()
                .filter(c -> !c.isDeleted())
                .map(c -> new IncidentAiContext.NoteItem(c.id(), c.commentType().name(), c.content(), c.createdAt()))
                .toList();

        List<IncidentAiContext.RelatedIncidentItem> related = relationshipRepository.findByIncidentId(incidentId)
                .stream()
                .map(r -> new IncidentAiContext.RelatedIncidentItem(
                        r.targetIncidentId().equals(incidentId) ? r.sourceIncidentId() : r.targetIncidentId(),
                        r.relationshipType().name(),
                        r.reason()
                ))
                .toList();

        List<IncidentAiContext.ResolutionItem> resolutions = incidentRepository.findResolutionsByIncidentId(incidentId)
                .stream()
                .map(r -> new IncidentAiContext.ResolutionItem(
                        r.id(), r.resolutionSummary(), r.rootCause(), r.rootCauseStatus(),
                        r.remediationActions(), r.resolvedAt()
                ))
                .toList();

        return new IncidentAiContext(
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
                inc.getFirstObservedAt(),
                inc.getCreatedAt(),
                inc.getAcknowledgedAt(),
                inc.getMitigatedAt(),
                inc.getResolvedAt(),
                detectionCtx,
                inc.getInvestigationSummary(),
                inc.getSuspectedCause(),
                evidence,
                timeline,
                notes,
                related,
                resolutions
        );
    }

    private Incident ensureIncidentExistsInProject(UUID projectId, UUID incidentId) {
        return incidentRepository.findByIdAndProjectId(incidentId, projectId)
                .orElseThrow(() -> new IncidentNotFoundException("Incident not found"));
    }

    private int boundSize(int requested) {
        int val = requested <= 0 ? 50 : requested;
        if (val > config.maxPageSize()) {
            throw new InvalidIncidentInputException("Page size must not exceed " + config.maxPageSize());
        }
        return val;
    }

    private UUID parseUuid(String raw, String errorMessage) {
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            throw new InvalidIncidentInputException(errorMessage);
        }
    }
}
