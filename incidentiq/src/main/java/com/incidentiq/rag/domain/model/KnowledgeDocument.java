package com.incidentiq.rag.domain.model;

import com.incidentiq.rag.domain.exception.InvalidRagInputException;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Rich domain aggregate representing a project-scoped knowledge base document
 * (runbook, technical guide, postmortem, or indexed historical incident).
 */
public final class KnowledgeDocument {

    private final UUID id;
    private final UUID projectId;
    private UUID serviceId;
    private String environment;
    private String title;
    private String description;
    private final DocumentType documentType;
    private final KnowledgeSourceType sourceType;
    private DocumentCategory category;
    private final String sourceResourceId;
    private String sourceFilename;
    private String contentChecksum;
    private UUID activeVersionId;
    private DocumentStatus status;
    private VerificationStatus verificationStatus;
    private final UUID createdBy;
    private final Instant createdAt;
    private Instant updatedAt;
    private Instant lastIndexedAt;
    private Instant deletedAt;
    private final long version;

    public KnowledgeDocument(
            UUID id,
            UUID projectId,
            UUID serviceId,
            String environment,
            String title,
            String description,
            DocumentType documentType,
            KnowledgeSourceType sourceType,
            DocumentCategory category,
            String sourceResourceId,
            String sourceFilename,
            String contentChecksum,
            UUID activeVersionId,
            DocumentStatus status,
            VerificationStatus verificationStatus,
            UUID createdBy,
            Instant createdAt,
            Instant updatedAt,
            Instant lastIndexedAt,
            Instant deletedAt,
            long version
    ) {
        this.id = Objects.requireNonNull(id, "document id must not be null");
        this.projectId = Objects.requireNonNull(projectId, "projectId must not be null");
        this.serviceId = serviceId;
        this.environment = environment;
        if (title == null || title.isBlank()) {
            throw new InvalidRagInputException("title must not be blank");
        }
        this.title = title.trim();
        this.description = description;
        this.documentType = Objects.requireNonNull(documentType, "documentType must not be null");
        this.sourceType = Objects.requireNonNull(sourceType, "sourceType must not be null");
        this.category = category != null ? category : DocumentCategory.GENERAL;
        this.sourceResourceId = sourceResourceId;
        this.sourceFilename = sourceFilename;
        if (contentChecksum == null || contentChecksum.isBlank()) {
            throw new InvalidRagInputException("contentChecksum must not be blank");
        }
        this.contentChecksum = contentChecksum;
        this.activeVersionId = activeVersionId;
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.verificationStatus = Objects.requireNonNull(verificationStatus, "verificationStatus must not be null");
        this.createdBy = createdBy;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        this.lastIndexedAt = lastIndexedAt;
        this.deletedAt = deletedAt;
        this.version = version;
    }

    public static KnowledgeDocument createNew(
            UUID id,
            UUID projectId,
            UUID serviceId,
            String environment,
            String title,
            String description,
            DocumentType documentType,
            KnowledgeSourceType sourceType,
            DocumentCategory category,
            String sourceResourceId,
            String sourceFilename,
            String contentChecksum,
            VerificationStatus verificationStatus,
            UUID createdBy,
            Instant now
    ) {
        return new KnowledgeDocument(
                id, projectId, serviceId, environment, title, description, documentType, sourceType,
                category, sourceResourceId, sourceFilename, contentChecksum, null,
                DocumentStatus.PENDING, verificationStatus, createdBy, now, now, null, null, 0L
        );
    }

    public boolean isDeleted() {
        return deletedAt != null || status == DocumentStatus.DELETED;
    }

    public void activateRevision(UUID versionId, String newChecksum, VerificationStatus updatedVerification, Instant now) {
        if (isDeleted()) {
            throw new InvalidRagInputException("Deleted knowledge document cannot activate revision");
        }
        this.activeVersionId = Objects.requireNonNull(versionId, "versionId must not be null");
        this.contentChecksum = Objects.requireNonNull(newChecksum, "newChecksum must not be null");
        if (updatedVerification != null) {
            this.verificationStatus = updatedVerification;
        }
        this.status = DocumentStatus.INDEXED;
        this.lastIndexedAt = now;
        this.updatedAt = now;
    }

    public void updateMetadata(
            UUID serviceId,
            String environment,
            String title,
            String description,
            DocumentCategory category,
            String newChecksum,
            Instant now
    ) {
        if (isDeleted()) {
            throw new InvalidRagInputException("Deleted knowledge document cannot be updated");
        }
        if (title != null && !title.isBlank()) {
            this.title = title.trim();
        }
        if (description != null) {
            this.description = description;
        }
        this.serviceId = serviceId;
        this.environment = environment;
        if (category != null) {
            this.category = category;
        }
        if (newChecksum != null && !newChecksum.isBlank()) {
            this.contentChecksum = newChecksum;
        }
        this.updatedAt = now;
    }

    public void markIndexingStarted(Instant now) {
        if (isDeleted()) {
            return;
        }
        if (this.activeVersionId == null) {
            this.status = DocumentStatus.INDEXING;
        }
        this.updatedAt = now;
    }

    public void markIndexingFailed(Instant now) {
        if (isDeleted()) {
            return;
        }
        // Keep previous active revision operational when reindexing fails
        if (this.activeVersionId == null) {
            this.status = DocumentStatus.FAILED;
        }
        this.updatedAt = now;
    }

    public void markStale(VerificationStatus nextVerification, Instant now) {
        if (isDeleted()) {
            return;
        }
        this.status = DocumentStatus.STALE;
        if (nextVerification != null) {
            this.verificationStatus = nextVerification;
        }
        this.updatedAt = now;
    }

    public void setVerificationStatus(VerificationStatus verificationStatus, Instant now) {
        if (isDeleted()) {
            throw new InvalidRagInputException("Cannot change verification status on deleted document");
        }
        this.verificationStatus = Objects.requireNonNull(verificationStatus);
        this.updatedAt = now;
    }

    public void markDeleted(Instant now) {
        this.status = DocumentStatus.DELETED;
        this.deletedAt = now;
        this.activeVersionId = null;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getProjectId() { return projectId; }
    public UUID getServiceId() { return serviceId; }
    public String getEnvironment() { return environment; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public DocumentType getDocumentType() { return documentType; }
    public KnowledgeSourceType getSourceType() { return sourceType; }
    public DocumentCategory getCategory() { return category; }
    public String getSourceResourceId() { return sourceResourceId; }
    public String getSourceFilename() { return sourceFilename; }
    public String getContentChecksum() { return contentChecksum; }
    public UUID getActiveVersionId() { return activeVersionId; }
    public DocumentStatus getStatus() { return status; }
    public VerificationStatus getVerificationStatus() { return verificationStatus; }
    public UUID getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getLastIndexedAt() { return lastIndexedAt; }
    public Instant getDeletedAt() { return deletedAt; }
    public long getVersion() { return version; }
}
