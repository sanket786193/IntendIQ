package com.incidentiq.project.domain.model;

import com.incidentiq.project.domain.exception.InvalidProjectInputException;
import com.incidentiq.project.domain.exception.ProjectArchivedException;
import java.text.Normalizer;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Project aggregate root managing project identity, URL-friendly slug uniqueness,
 * lifecycle transitions ({@code ACTIVE <-> ARCHIVED}), and archival invariants.
 */
public final class Project {

    private static final int MAX_NAME_LENGTH = 150;
    private static final int MAX_SLUG_LENGTH = 150;
    private static final Pattern VALID_SLUG = Pattern.compile("^[a-z0-9]+(?:-[a-z0-9]+)*$");

    private final ProjectId id;
    private String name;
    private final String slug;
    private String description;
    private ProjectStatus status;
    private final UUID createdBy;
    private final Instant createdAt;
    private Instant updatedAt;
    private Instant archivedAt;
    private Long version;

    private Project(
            ProjectId id,
            String name,
            String slug,
            String description,
            ProjectStatus status,
            UUID createdBy,
            Instant createdAt,
            Instant updatedAt,
            Instant archivedAt,
            Long version
    ) {
        this.id = Objects.requireNonNull(id, "Project id must not be null");
        this.name = validateName(name);
        this.slug = validateSlug(slug);
        this.description = normalizeDescription(description);
        this.status = Objects.requireNonNull(status, "Project status must not be null");
        this.createdBy = Objects.requireNonNull(createdBy, "createdBy must not be null");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        this.archivedAt = archivedAt;
        this.version = version;
    }

    public static Project create(String name, String description, UUID createdBy, Instant now) {
        String validName = validateName(name);
        String slug = generateSlug(validName);
        return new Project(
                ProjectId.generate(),
                validName,
                slug,
                description,
                ProjectStatus.ACTIVE,
                createdBy,
                now,
                now,
                null,
                null
        );
    }

    public static Project reconstitute(
            ProjectId id,
            String name,
            String slug,
            String description,
            ProjectStatus status,
            UUID createdBy,
            Instant createdAt,
            Instant updatedAt,
            Instant archivedAt,
            Long version
    ) {
        return new Project(
                id, name, slug, description, status,
                createdBy, createdAt, updatedAt, archivedAt, version
        );
    }

    public void updateDetails(String name, String description, Instant now) {
        ensureActive();
        if (name != null) {
            this.name = validateName(name);
        }
        if (description != null) {
            this.description = normalizeDescription(description);
        }
        this.updatedAt = Objects.requireNonNull(now, "updatedAt must not be null");
    }

    public void archive(Instant now) {
        if (status == ProjectStatus.ARCHIVED) {
            throw new ProjectArchivedException("Project is already archived");
        }
        this.status = ProjectStatus.ARCHIVED;
        this.archivedAt = Objects.requireNonNull(now, "archivedAt must not be null");
        this.updatedAt = now;
    }

    public void restore(Instant now) {
        if (status != ProjectStatus.ARCHIVED) {
            throw new InvalidProjectInputException("Only archived projects can be restored");
        }
        this.status = ProjectStatus.ACTIVE;
        this.archivedAt = null;
        this.updatedAt = Objects.requireNonNull(now, "updatedAt must not be null");
    }

    public void ensureActive() {
        if (status == ProjectStatus.ARCHIVED) {
            throw new ProjectArchivedException("Archived projects do not allow modifications");
        }
    }

    public static String generateSlug(String name) {
        String validName = validateName(name);
        String normalized = Normalizer.normalize(validName, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (normalized.length() > MAX_SLUG_LENGTH) {
            normalized = normalized.substring(0, MAX_SLUG_LENGTH).replaceAll("-+$", "");
        }
        return validateSlug(normalized);
    }

    private static String validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidProjectInputException("Project name must not be blank");
        }
        String trimmed = name.trim();
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new InvalidProjectInputException("Project name must not exceed " + MAX_NAME_LENGTH + " characters");
        }
        return trimmed;
    }

    private static String validateSlug(String slug) {
        if (slug == null || slug.isBlank() || slug.length() < 2 || slug.length() > MAX_SLUG_LENGTH
                || !VALID_SLUG.matcher(slug).matches()) {
            throw new InvalidProjectInputException("Project slug must contain at least 2 alphanumeric characters");
        }
        return slug;
    }

    private static String normalizeDescription(String description) {
        if (description == null) {
            return null;
        }
        String trimmed = description.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public ProjectId getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getSlug() {
        return slug;
    }

    public String getDescription() {
        return description;
    }

    public ProjectStatus getStatus() {
        return status;
    }

    public UUID getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }

    public Long getVersion() {
        return version;
    }
}
