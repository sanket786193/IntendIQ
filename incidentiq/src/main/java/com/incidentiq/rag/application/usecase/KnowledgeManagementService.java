package com.incidentiq.rag.application.usecase;

import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.application.result.ProjectAccessContext;
import com.incidentiq.project.domain.exception.ProjectArchivedException;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.project.domain.model.ProjectStatus;
import com.incidentiq.rag.application.command.CreateKnowledgeDocumentCommand;
import com.incidentiq.rag.application.command.UpdateKnowledgeDocumentCommand;
import com.incidentiq.rag.application.command.UploadKnowledgeDocumentCommand;
import com.incidentiq.rag.application.port.in.IndexHistoricalIncidentUseCase;
import com.incidentiq.rag.application.port.in.ManageKnowledgeUseCase;
import com.incidentiq.rag.application.port.out.DocumentParserPort;
import com.incidentiq.rag.application.port.out.DocumentParserPort.ParsedDocument;
import com.incidentiq.rag.application.port.out.EmbeddingProviderPort;
import com.incidentiq.rag.application.port.out.IncidentKnowledgeSourcePort;
import com.incidentiq.rag.application.port.out.IncidentKnowledgeSourcePort.HistoricalIncidentSnapshot;
import com.incidentiq.rag.application.port.out.KnowledgeRepositoryPort;
import com.incidentiq.rag.application.port.out.KnowledgeRepositoryPort.KnowledgeStatisticsSummary;
import com.incidentiq.rag.application.port.out.RagConfigPort;
import com.incidentiq.rag.application.port.out.RagEventPublisherPort;
import com.incidentiq.rag.application.port.out.RagMetricsPort;
import com.incidentiq.rag.application.result.DocumentIngestionResult;
import com.incidentiq.rag.domain.event.RagLifecycleDomainEvent;
import com.incidentiq.rag.domain.exception.EmbeddingProviderException;
import com.incidentiq.rag.domain.exception.InvalidRagInputException;
import com.incidentiq.rag.domain.exception.KnowledgeDocumentNotFoundException;
import com.incidentiq.rag.domain.exception.RagAccessDeniedException;
import com.incidentiq.rag.domain.exception.RagVersionConflictException;
import com.incidentiq.rag.domain.model.DocumentCategory;
import com.incidentiq.rag.domain.model.DocumentChunk;
import com.incidentiq.rag.domain.model.DocumentStatus;
import com.incidentiq.rag.domain.model.DocumentType;
import com.incidentiq.rag.domain.model.DocumentVersionStatus;
import com.incidentiq.rag.domain.model.EmbeddingModelDescriptor;
import com.incidentiq.rag.domain.model.EmbeddingProviderType;
import com.incidentiq.rag.domain.model.IndexingJob;
import com.incidentiq.rag.domain.model.KnowledgeDocument;
import com.incidentiq.rag.domain.model.KnowledgeDocumentVersion;
import com.incidentiq.rag.domain.model.KnowledgeSourceType;
import com.incidentiq.rag.domain.model.ProjectRagSettings;
import com.incidentiq.rag.domain.model.VerificationStatus;
import com.incidentiq.rag.domain.service.ChecksumCalculator;
import com.incidentiq.rag.domain.service.DocumentSanitizer;
import com.incidentiq.service.application.port.in.ServiceDirectoryPort;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class KnowledgeManagementService implements ManageKnowledgeUseCase, IndexHistoricalIncidentUseCase {

    private static final UUID SYSTEM_ACTOR_ID = UUID.fromString("00000000-0000-0000-0000-000000000000");

    private final KnowledgeRepositoryPort repository;
    private final ProjectAccessPort projectAccessPort;
    private final ServiceDirectoryPort serviceDirectoryPort;
    private final DocumentParserPort parserPort;
    private final List<EmbeddingProviderPort> embeddingProviders;
    private final IncidentKnowledgeSourcePort incidentSourcePort;
    private final RagEventPublisherPort eventPublisher;
    private final RagConfigPort config;
    private final RagMetricsPort metrics;
    private final RecordResourceAuditUseCase auditUseCase;
    private final Clock clock;

    public KnowledgeManagementService(
            KnowledgeRepositoryPort repository,
            ProjectAccessPort projectAccessPort,
            ServiceDirectoryPort serviceDirectoryPort,
            DocumentParserPort parserPort,
            List<EmbeddingProviderPort> embeddingProviders,
            IncidentKnowledgeSourcePort incidentSourcePort,
            RagEventPublisherPort eventPublisher,
            RagConfigPort config,
            RagMetricsPort metrics,
            RecordResourceAuditUseCase auditUseCase,
            Clock clock
    ) {
        this.repository = repository;
        this.projectAccessPort = projectAccessPort;
        this.serviceDirectoryPort = serviceDirectoryPort;
        this.parserPort = parserPort;
        this.embeddingProviders = embeddingProviders;
        this.incidentSourcePort = incidentSourcePort;
        this.eventPublisher = eventPublisher;
        this.config = config;
        this.metrics = metrics;
        this.auditUseCase = auditUseCase;
        this.clock = clock;
    }

    @Override
    @Transactional
    public DocumentIngestionResult createTextDocument(CreateKnowledgeDocumentCommand cmd) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                cmd.projectId(), cmd.actingUserId(), ProjectPermission.MANAGE_KNOWLEDGE
        );
        ensureProjectActive(access);
        ensureRagOperational();
        validateServiceScope(cmd.projectId(), cmd.serviceId());

        String cleanContent = DocumentSanitizer.sanitizeAndBound(cmd.content(), config.maxExtractedCharacters());
        if (cleanContent == null || cleanContent.isBlank()) {
            throw new InvalidRagInputException("Knowledge document content must not be blank");
        }
        String cleanTitle = DocumentSanitizer.sanitizeSingleLine(cmd.title(), 255);
        if (cleanTitle == null || cleanTitle.isBlank()) {
            throw new InvalidRagInputException("Knowledge document title must not be blank");
        }
        String cleanDesc = DocumentSanitizer.sanitizeAndBound(cmd.description(), 2000);
        String checksum = ChecksumCalculator.sha256Hex(cleanContent);

        Optional<KnowledgeDocument> dup = repository.findActiveByChecksum(cmd.projectId(), cmd.documentType(), checksum);
        if (dup.isPresent()) {
            KnowledgeDocument existing = dup.get();
            List<KnowledgeDocumentVersion> versions = repository.findVersionsByDocumentId(cmd.projectId(), existing.getId());
            KnowledgeDocumentVersion latestVer = versions.isEmpty() ? null : versions.getFirst();
            return new DocumentIngestionResult(existing, latestVer, null, true);
        }

        Instant now = Instant.now(clock);
        KnowledgeDocument doc = KnowledgeDocument.createNew(
                UUID.randomUUID(),
                cmd.projectId(),
                cmd.serviceId(),
                normalizeEnv(cmd.environment()),
                cleanTitle,
                cleanDesc,
                cmd.documentType(),
                KnowledgeSourceType.API_TEXT,
                cmd.category(),
                null,
                null,
                checksum,
                VerificationStatus.UNVERIFIED,
                cmd.actingUserId(),
                now
        );
        return persistNewDocumentAndQueue(
                doc, "TEXT", cleanContent, Map.of("submittedVia", "API_TEXT"),
                ResourceAuditAction.KNOWLEDGE_DOCUMENT_CREATED, cmd.actingUserId(), now
        );
    }

    @Override
    @Transactional
    public DocumentIngestionResult uploadFileDocument(UploadKnowledgeDocumentCommand cmd) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                cmd.projectId(), cmd.actingUserId(), ProjectPermission.MANAGE_KNOWLEDGE
        );
        ensureProjectActive(access);
        ensureRagOperational();
        validateServiceScope(cmd.projectId(), cmd.serviceId());

        ParsedDocument parsed = parserPort.parse(
                cmd.filename(),
                cmd.declaredContentType(),
                cmd.contentBytes(),
                config.maxUploadBytes(),
                config.maxExtractedCharacters()
        );

        String cleanTitle = DocumentSanitizer.sanitizeSingleLine(
                (cmd.title() == null || cmd.title().isBlank()) ? cmd.filename() : cmd.title(), 255
        );
        String cleanDesc = DocumentSanitizer.sanitizeAndBound(cmd.description(), 2000);
        String safeFilename = DocumentSanitizer.sanitizeSingleLine(cmd.filename(), 255);
        String checksum = ChecksumCalculator.sha256Hex(parsed.extractedText());

        Optional<KnowledgeDocument> dup = repository.findActiveByChecksum(cmd.projectId(), cmd.documentType(), checksum);
        if (dup.isPresent()) {
            KnowledgeDocument existing = dup.get();
            List<KnowledgeDocumentVersion> versions = repository.findVersionsByDocumentId(cmd.projectId(), existing.getId());
            KnowledgeDocumentVersion latestVer = versions.isEmpty() ? null : versions.getFirst();
            return new DocumentIngestionResult(existing, latestVer, null, true);
        }

        Instant now = Instant.now(clock);
        KnowledgeDocument doc = KnowledgeDocument.createNew(
                UUID.randomUUID(),
                cmd.projectId(),
                cmd.serviceId(),
                normalizeEnv(cmd.environment()),
                cleanTitle,
                cleanDesc,
                cmd.documentType(),
                KnowledgeSourceType.FILE_UPLOAD,
                cmd.category(),
                null,
                safeFilename,
                checksum,
                VerificationStatus.UNVERIFIED,
                cmd.actingUserId(),
                now
        );
        return persistNewDocumentAndQueue(
                doc, parsed.detectedFormat(), parsed.extractedText(), parsed.extractedMetadata(),
                ResourceAuditAction.KNOWLEDGE_DOCUMENT_UPLOADED, cmd.actingUserId(), now
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<KnowledgeDocument> listDocuments(
            UUID projectId, UUID actingUserId, DocumentType typeFilter, String statusFilter, int page, int size
    ) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_KNOWLEDGE);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 50);
        List<KnowledgeDocument> items = repository.findDocumentsByProject(projectId, typeFilter, statusFilter, safePage, safeSize);
        long total = repository.countDocumentsByProject(projectId, typeFilter, statusFilter);
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / safeSize);
        return new PagedResponse<>(items, safePage, safeSize, total, totalPages, safePage == 0, safePage + 1 >= totalPages);
    }

    @Override
    @Transactional(readOnly = true)
    public KnowledgeDocument getDocument(UUID projectId, UUID documentId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_KNOWLEDGE);
        return repository.findDocumentById(projectId, documentId)
                .filter(d -> !d.isDeleted())
                .orElseThrow(() -> new KnowledgeDocumentNotFoundException("Knowledge document not found"));
    }

    @Override
    @Transactional
    public KnowledgeDocument updateDocument(UpdateKnowledgeDocumentCommand cmd) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                cmd.projectId(), cmd.actingUserId(), ProjectPermission.MANAGE_KNOWLEDGE
        );
        ensureProjectActive(access);
        KnowledgeDocument doc = repository.findDocumentById(cmd.projectId(), cmd.documentId())
                .filter(d -> !d.isDeleted())
                .orElseThrow(() -> new KnowledgeDocumentNotFoundException("Knowledge document not found"));

        if (access.memberRole() == ProjectRole.RESPONDER
                && doc.getCreatedBy() != null
                && !cmd.actingUserId().equals(doc.getCreatedBy())) {
            throw new RagAccessDeniedException("Responders may only edit knowledge documents they created");
        }
        if (cmd.verificationStatus() != null && access.memberRole() == ProjectRole.RESPONDER) {
            throw new RagAccessDeniedException("Only OWNER or MAINTAINER may modify verification status");
        }
        if (cmd.expectedVersion() != null && !cmd.expectedVersion().equals(doc.getVersion())) {
            throw new RagVersionConflictException("Knowledge document version conflict");
        }
        validateServiceScope(cmd.projectId(), cmd.serviceId());

        Instant now = Instant.now(clock);
        String cleanContent = cmd.content() != null && !cmd.content().isBlank()
                ? DocumentSanitizer.sanitizeAndBound(cmd.content(), config.maxExtractedCharacters())
                : null;
        String newChecksum = cleanContent != null ? ChecksumCalculator.sha256Hex(cleanContent) : null;
        boolean contentChanged = newChecksum != null && !newChecksum.equals(doc.getContentChecksum());

        long expectedVer = doc.getVersion();
        doc.updateMetadata(
                cmd.serviceId() != null ? cmd.serviceId() : doc.getServiceId(),
                cmd.environment() != null ? normalizeEnv(cmd.environment()) : doc.getEnvironment(),
                DocumentSanitizer.sanitizeSingleLine(cmd.title(), 255),
                DocumentSanitizer.sanitizeAndBound(cmd.description(), 2000),
                cmd.category(),
                newChecksum,
                now
        );
        if (cmd.verificationStatus() != null) {
            doc.setVerificationStatus(cmd.verificationStatus(), now);
        }
        if (!repository.updateDocumentWithExpectedVersion(doc, expectedVer)) {
            throw new RagVersionConflictException("Concurrent update conflict on knowledge document");
        }

        if (contentChanged) {
            queueRevisionForDocument(doc, "TEXT", cleanContent, Map.of("reason", "CONTENT_UPDATE"), cmd.actingUserId(), now);
        }
        auditUseCase.record(
                cmd.actingUserId(), cmd.projectId(), doc.getServiceId(),
                ResourceAuditAction.KNOWLEDGE_DOCUMENT_UPDATED, "KNOWLEDGE_DOCUMENT", doc.getId(),
                AuditOutcome.SUCCESS, Map.of("reindexed", contentChanged)
        );
        return repository.findDocumentById(cmd.projectId(), doc.getId()).orElse(doc);
    }

    @Override
    @Transactional
    public DocumentIngestionResult reindexDocument(UUID projectId, UUID documentId, UUID actingUserId) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.REINDEX_KNOWLEDGE
        );
        ensureProjectActive(access);
        ensureRagOperational();

        KnowledgeDocument doc = repository.findDocumentById(projectId, documentId)
                .filter(d -> !d.isDeleted())
                .orElseThrow(() -> new KnowledgeDocumentNotFoundException("Knowledge document not found"));

        List<KnowledgeDocumentVersion> versions = repository.findVersionsByDocumentId(projectId, documentId);
        if (versions.isEmpty()) {
            throw new InvalidRagInputException("No stored document content available to reindex");
        }
        KnowledgeDocumentVersion latest = versions.getFirst();
        Instant now = Instant.now(clock);
        DocumentIngestionResult res = queueRevisionForDocument(
                doc, latest.rawFormat(), latest.sanitizedContent(), latest.sourceMetadata(), actingUserId, now
        );
        auditUseCase.record(
                actingUserId, projectId, doc.getServiceId(),
                ResourceAuditAction.KNOWLEDGE_DOCUMENT_REINDEXED, "KNOWLEDGE_DOCUMENT", doc.getId(),
                AuditOutcome.SUCCESS, Map.of("revision", res.version().revision())
        );
        return res;
    }

    @Override
    @Transactional
    public KnowledgeDocument verifyDocument(UUID projectId, UUID documentId, UUID actingUserId, VerificationStatus status) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.VERIFY_KNOWLEDGE
        );
        ensureProjectActive(access);
        KnowledgeDocument doc = repository.findDocumentById(projectId, documentId)
                .filter(d -> !d.isDeleted())
                .orElseThrow(() -> new KnowledgeDocumentNotFoundException("Knowledge document not found"));
        long expectedVer = doc.getVersion();
        doc.setVerificationStatus(status, Instant.now(clock));
        if (!repository.updateDocumentWithExpectedVersion(doc, expectedVer)) {
            throw new RagVersionConflictException("Concurrent update conflict verifying knowledge document");
        }
        auditUseCase.record(
                actingUserId, projectId, doc.getServiceId(),
                ResourceAuditAction.KNOWLEDGE_DOCUMENT_VERIFIED, "KNOWLEDGE_DOCUMENT", doc.getId(),
                AuditOutcome.SUCCESS, Map.of("verificationStatus", status.name())
        );
        return repository.findDocumentById(projectId, documentId).orElse(doc);
    }

    @Override
    @Transactional
    public void deleteDocument(UUID projectId, UUID documentId, UUID actingUserId, String reason) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.DELETE_KNOWLEDGE
        );
        ensureProjectActive(access);
        KnowledgeDocument doc = repository.findDocumentById(projectId, documentId)
                .filter(d -> !d.isDeleted())
                .orElseThrow(() -> new KnowledgeDocumentNotFoundException("Knowledge document not found"));

        Instant now = Instant.now(clock);
        long expectedVer = doc.getVersion();
        doc.markDeleted(now);
        if (!repository.updateDocumentWithExpectedVersion(doc, expectedVer)) {
            throw new RagVersionConflictException("Concurrent update conflict deleting knowledge document");
        }
        repository.cancelPendingJobsForDocument(documentId, now, "Document deleted by authorized user");
        repository.deleteChunksAndEmbeddingsByDocumentId(documentId);

        String cleanReason = DocumentSanitizer.sanitizeSingleLine(reason, 300);
        eventPublisher.publishDocumentDeleted(new RagLifecycleDomainEvent(
                "KNOWLEDGE_DOCUMENT_DELETED", doc.getId(), null, null,
                projectId, doc.getServiceId(), doc.getEnvironment(),
                0, doc.getDocumentType().name(), doc.getSourceType().name(), 0, null, null,
                actingUserId, cleanReason, doc.getVersion() + 1, MDC.get("correlationId"), null, now
        ));
        auditUseCase.record(
                actingUserId, projectId, doc.getServiceId(),
                ResourceAuditAction.KNOWLEDGE_DOCUMENT_DELETED, "KNOWLEDGE_DOCUMENT", doc.getId(),
                AuditOutcome.SUCCESS, Map.of("reason", cleanReason != null ? cleanReason : "Deleted")
        );
        metrics.recordDocumentDeleted();
    }

    @Override
    @Transactional(readOnly = true)
    public List<KnowledgeDocumentVersion> listVersions(UUID projectId, UUID documentId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_KNOWLEDGE);
        repository.findDocumentById(projectId, documentId)
                .filter(d -> !d.isDeleted())
                .orElseThrow(() -> new KnowledgeDocumentNotFoundException("Knowledge document not found"));
        return repository.findVersionsByDocumentId(projectId, documentId);
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<DocumentChunk> listChunks(UUID projectId, UUID documentId, UUID actingUserId, int page, int size) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_KNOWLEDGE);
        KnowledgeDocument doc = repository.findDocumentById(projectId, documentId)
                .filter(d -> !d.isDeleted())
                .orElseThrow(() -> new KnowledgeDocumentNotFoundException("Knowledge document not found"));
        if (doc.getActiveVersionId() == null) {
            return new PagedResponse<>(List.of(), 0, Math.min(Math.max(1, size), 50), 0, 0, true, true);
        }
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 50);
        List<DocumentChunk> items = repository.findChunksByVersionId(projectId, doc.getActiveVersionId(), safePage, safeSize);
        long total = repository.countChunksByVersionId(projectId, doc.getActiveVersionId());
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / safeSize);
        return new PagedResponse<>(items, safePage, safeSize, total, totalPages, safePage == 0, safePage + 1 >= totalPages);
    }

    @Override
    @Transactional(readOnly = true)
    public KnowledgeStatisticsSummary getStatistics(UUID projectId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.VIEW_KNOWLEDGE);
        return repository.getProjectStatistics(projectId);
    }

    @Override
    @Transactional
    public void onIncidentResolved(
            UUID kafkaEventId, UUID projectId, UUID incidentId, long incidentVersion, String correlationId, Instant occurredAt
    ) {
        if (!config.isRagEnabled() || !config.isHistoricalAutoIndexEnabled()) {
            return;
        }
        ProjectRagSettings settings = repository.findProjectSettings(projectId).orElse(null);
        if (settings != null && (!settings.ragEnabled() || !settings.autoIndexIncidents())) {
            return;
        }

        HistoricalIncidentSnapshot snap = incidentSourcePort.loadHistoricalIncident(projectId, incidentId);
        String body = formatHistoricalIncidentContent(snap);
        String cleanBody = DocumentSanitizer.sanitizeAndBound(body, config.maxExtractedCharacters());
        String checksum = ChecksumCalculator.sha256Hex(cleanBody);
        VerificationStatus verification = "CONFIRMED".equalsIgnoreCase(snap.rootCauseStatus())
                ? VerificationStatus.VERIFIED
                : VerificationStatus.UNVERIFIED;

        Instant now = Instant.now(clock);
        Optional<KnowledgeDocument> existingOpt = repository.findActiveBySource(
                projectId, KnowledgeSourceType.INCIDENT_LIFECYCLE, incidentId.toString()
        );
        if (existingOpt.isPresent()) {
            KnowledgeDocument existing = existingOpt.get();
            if (checksum.equals(existing.getContentChecksum())
                    && existing.getVerificationStatus() == verification
                    && existing.getStatus() == DocumentStatus.INDEXED) {
                return;
            }
            long expectedVer = existing.getVersion();
            existing.updateMetadata(
                    snap.serviceId(), snap.environment(),
                    DocumentSanitizer.sanitizeSingleLine(snap.incidentReference() + " - " + snap.title(), 255),
                    DocumentSanitizer.sanitizeAndBound(snap.latestResolutionSummary(), 2000),
                    existing.getCategory(), checksum, now
            );
            existing.setVerificationStatus(verification, now);
            if (repository.updateDocumentWithExpectedVersion(existing, expectedVer)) {
                queueRevisionForDocument(
                        existing, "STRUCTURED_INCIDENT", cleanBody,
                        Map.of("incidentReference", snap.incidentReference(), "incidentVersion", incidentVersion),
                        SYSTEM_ACTOR_ID, now
                );
            }
            return;
        }

        DocumentType docType = snap.postmortemSummary() != null ? DocumentType.POSTMORTEM : DocumentType.HISTORICAL_INCIDENT;
        KnowledgeDocument doc = KnowledgeDocument.createNew(
                UUID.randomUUID(),
                projectId,
                snap.serviceId(),
                snap.environment(),
                DocumentSanitizer.sanitizeSingleLine(snap.incidentReference() + " - " + snap.title(), 255),
                DocumentSanitizer.sanitizeAndBound(snap.latestResolutionSummary(), 2000),
                docType,
                KnowledgeSourceType.INCIDENT_LIFECYCLE,
                DocumentCategory.GENERAL,
                incidentId.toString(),
                null,
                checksum,
                verification,
                SYSTEM_ACTOR_ID,
                now
        );
        persistNewDocumentAndQueue(
                doc, "STRUCTURED_INCIDENT", cleanBody,
                Map.of("incidentReference", snap.incidentReference(), "kafkaEventId", String.valueOf(kafkaEventId)),
                ResourceAuditAction.KNOWLEDGE_DOCUMENT_CREATED, SYSTEM_ACTOR_ID, now
        );
    }

    @Override
    @Transactional
    public void onIncidentReopened(
            UUID kafkaEventId, UUID projectId, UUID incidentId, long incidentVersion, String reason, Instant occurredAt
    ) {
        repository.findActiveBySource(projectId, KnowledgeSourceType.INCIDENT_LIFECYCLE, incidentId.toString())
                .ifPresent(doc -> {
                    long ver = doc.getVersion();
                    doc.markStale(VerificationStatus.STALE, Instant.now(clock));
                    repository.updateDocumentWithExpectedVersion(doc, ver);
                });
    }

    @Override
    @Transactional
    public void onIncidentMerged(
            UUID kafkaEventId, UUID projectId, UUID sourceIncidentId, UUID targetIncidentId, long incidentVersion, Instant occurredAt
    ) {
        repository.findActiveBySource(projectId, KnowledgeSourceType.INCIDENT_LIFECYCLE, sourceIncidentId.toString())
                .ifPresent(doc -> {
                    long ver = doc.getVersion();
                    doc.markStale(VerificationStatus.STALE, Instant.now(clock));
                    repository.updateDocumentWithExpectedVersion(doc, ver);
                });
    }

    private DocumentIngestionResult persistNewDocumentAndQueue(
            KnowledgeDocument doc,
            String rawFormat,
            String cleanContent,
            Map<String, Object> meta,
            ResourceAuditAction auditAction,
            UUID actorId,
            Instant now
    ) {
        checkBacklog();
        EmbeddingModelDescriptor embModel = resolveEmbeddingProvider().describeModel();
        KnowledgeDocument savedDoc = repository.insertDocument(doc);
        KnowledgeDocumentVersion version = repository.insertVersion(new KnowledgeDocumentVersion(
                UUID.randomUUID(), savedDoc.getProjectId(), savedDoc.getId(), 1, savedDoc.getContentChecksum(),
                rawFormat, cleanContent, meta, embModel.modelKey(), embModel.dimensions(),
                embModel.preprocessingVersion(), DocumentVersionStatus.PENDING, now, null
        ));
        IndexingJob job = repository.insertIndexingJob(IndexingJob.createQueued(
                UUID.randomUUID(), savedDoc.getProjectId(), savedDoc.getId(), version.id(),
                null, config.indexingMaxAttempts(), now
        ));
        eventPublisher.publishIndexingRequested(new RagLifecycleDomainEvent(
                "KNOWLEDGE_INDEXING_REQUESTED", savedDoc.getId(), version.id(), job.getId(),
                savedDoc.getProjectId(), savedDoc.getServiceId(), savedDoc.getEnvironment(),
                version.revision(), savedDoc.getDocumentType().name(), savedDoc.getSourceType().name(),
                0, embModel.modelKey(), null, actorId, null, savedDoc.getVersion(),
                MDC.get("correlationId"), null, now
        ));
        auditUseCase.record(
                actorId, savedDoc.getProjectId(), savedDoc.getServiceId(),
                auditAction, "KNOWLEDGE_DOCUMENT", savedDoc.getId(),
                AuditOutcome.SUCCESS, Map.of("documentType", savedDoc.getDocumentType().name(), "revision", 1)
        );
        metrics.recordDocumentCreated(savedDoc.getDocumentType().name());
        return new DocumentIngestionResult(savedDoc, version, job, false);
    }

    private DocumentIngestionResult queueRevisionForDocument(
            KnowledgeDocument doc,
            String rawFormat,
            String cleanContent,
            Map<String, Object> meta,
            UUID actorId,
            Instant now
    ) {
        checkBacklog();
        EmbeddingModelDescriptor embModel = resolveEmbeddingProvider().describeModel();
        int nextRevision = repository.findMaxRevision(doc.getId()) + 1;
        KnowledgeDocumentVersion version = repository.insertVersion(new KnowledgeDocumentVersion(
                UUID.randomUUID(), doc.getProjectId(), doc.getId(), nextRevision, ChecksumCalculator.sha256Hex(cleanContent),
                rawFormat, cleanContent, meta, embModel.modelKey(), embModel.dimensions(),
                embModel.preprocessingVersion(), DocumentVersionStatus.PENDING, now, null
        ));
        IndexingJob job = repository.insertIndexingJob(IndexingJob.createQueued(
                UUID.randomUUID(), doc.getProjectId(), doc.getId(), version.id(),
                null, config.indexingMaxAttempts(), now
        ));
        eventPublisher.publishIndexingRequested(new RagLifecycleDomainEvent(
                "KNOWLEDGE_INDEXING_REQUESTED", doc.getId(), version.id(), job.getId(),
                doc.getProjectId(), doc.getServiceId(), doc.getEnvironment(),
                version.revision(), doc.getDocumentType().name(), doc.getSourceType().name(),
                0, embModel.modelKey(), null, actorId, null, doc.getVersion(),
                MDC.get("correlationId"), null, now
        ));
        return new DocumentIngestionResult(doc, version, job, false);
    }

    private String formatHistoricalIncidentContent(HistoricalIncidentSnapshot s) {
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(s.incidentReference()).append(": ").append(s.title()).append("\n\n");
        sb.append("Service: ").append(s.serviceName()).append(" | Environment: ").append(s.environment())
                .append(" | Severity: ").append(s.severity()).append("\n\n");
        if (s.ruleType() != null || s.detectionReason() != null) {
            sb.append("## Symptoms & Detection\n")
                    .append("Rule: ").append(s.ruleType())
                    .append(" | Fingerprint: ").append(s.fingerprint()).append("\n")
                    .append(s.detectionReason() != null ? s.detectionReason() : s.description()).append("\n\n");
        }
        sb.append("## Root Cause (Verification Status: ").append(s.rootCauseStatus()).append(")\n");
        sb.append(s.latestRootCause() != null ? s.latestRootCause()
                : (s.humanSuspectedCause() != null ? "Unverified suspected cause: " + s.humanSuspectedCause() : "Root cause not recorded"))
                .append("\n\n");
        if (s.latestRemediationActions() != null || s.latestResolutionSummary() != null) {
            sb.append("## Resolution & Remediation Actions\n");
            if (s.latestResolutionSummary() != null) sb.append(s.latestResolutionSummary()).append("\n");
            if (s.latestRemediationActions() != null) sb.append(s.latestRemediationActions()).append("\n\n");
        }
        if (s.postmortemSummary() != null) {
            sb.append("## Postmortem (").append(s.postmortemStatus()).append(")\n")
                    .append(s.postmortemSummary()).append("\n");
            if (s.postmortemLessonsLearned() != null) {
                sb.append("Lessons Learned: ").append(s.postmortemLessonsLearned()).append("\n");
            }
            if (s.postmortemPreventiveActions() != null && !s.postmortemPreventiveActions().isEmpty()) {
                sb.append("Preventive Actions: ").append(String.join("; ", s.postmortemPreventiveActions())).append("\n");
            }
        }
        return sb.toString();
    }

    private EmbeddingProviderPort resolveEmbeddingProvider() {
        EmbeddingProviderType selected = config.embeddingProvider();
        return embeddingProviders.stream()
                .filter(p -> p.supports(selected))
                .findFirst()
                .orElseThrow(() -> new EmbeddingProviderException(
                        "UNSUPPORTED_EMBEDDING_PROVIDER",
                        "No embedding adapter registered for provider " + selected,
                        false, null, null
                ));
    }

    private void checkBacklog() {
        if (repository.countQueuedOrRunningJobs() >= config.indexingMaxBacklog()) {
            throw new InvalidRagInputException("Knowledge indexing backlog limit reached; please try again shortly");
        }
    }

    private void ensureProjectActive(ProjectAccessContext access) {
        if (access.projectStatus() == ProjectStatus.ARCHIVED) {
            throw new ProjectArchivedException("Archived projects do not allow knowledge base mutations");
        }
    }

    private void ensureRagOperational() {
        if (!config.isRagEnabled()) {
            throw new InvalidRagInputException("RAG knowledge base ingestion is disabled in system configuration");
        }
    }

    private void validateServiceScope(UUID projectId, UUID serviceId) {
        if (serviceId == null) {
            return;
        }
        serviceDirectoryPort.findServiceMetadata(projectId, serviceId)
                .orElseThrow(() -> new InvalidRagInputException("Referenced service does not belong to project"));
    }

    private String normalizeEnv(String env) {
        return (env == null || env.isBlank()) ? null : env.trim().toUpperCase(java.util.Locale.ROOT);
    }
}
