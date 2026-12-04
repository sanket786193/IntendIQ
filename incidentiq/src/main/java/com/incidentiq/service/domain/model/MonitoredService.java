package com.incidentiq.service.domain.model;

import com.incidentiq.service.domain.exception.InvalidServiceEnvironmentException;
import com.incidentiq.service.domain.exception.InvalidServiceInputException;
import com.incidentiq.service.domain.exception.InvalidServiceStatusException;
import java.text.Normalizer;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Aggregate root representing a monitored microservice registered within a project and environment.
 */
public final class MonitoredService {

    private static final int MAX_NAME_LENGTH = 150;
    private static final int MAX_SLUG_LENGTH = 150;
    private static final Pattern VALID_SLUG = Pattern.compile("^[a-z0-9]+(?:-[a-z0-9]+)*$");

    private final ServiceId id;
    private final UUID projectId;
    private String name;
    private final String slug;
    private String description;
    private final ServiceEnvironment environment;
    private String technologyStack;
    private String serviceVersion;
    private ServiceStatus status;
    private final UUID createdBy;
    private final Instant createdAt;
    private Instant updatedAt;
    private Instant archivedAt;
    private Long version;

    private MonitoredService(
            ServiceId id,
            UUID projectId,
            String name,
            String slug,
            String description,
            ServiceEnvironment environment,
            String technologyStack,
            String serviceVersion,
            ServiceStatus status,
            UUID createdBy,
            Instant createdAt,
            Instant updatedAt,
            Instant archivedAt,
            Long version
    ) {
        this.id = Objects.requireNonNull(id, "Service id must not be null");
        this.projectId = Objects.requireNonNull(projectId, "projectId must not be null");
        this.name = validateName(name);
        this.slug = validateSlug(slug);
        this.description = trimToNull(description);
        if (environment == null) {
            throw new InvalidServiceEnvironmentException("Service environment is required");
        }
        this.environment = environment;
        this.technologyStack = validateOptional(technologyStack, 150, "Technology stack");
        this.serviceVersion = validateOptional(serviceVersion, 100, "Service version");
        this.status = Objects.requireNonNull(status, "Service status must not be null");
        this.createdBy = Objects.requireNonNull(createdBy, "createdBy must not be null");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt must not be null");
        this.archivedAt = archivedAt;
        this.version = version;
    }

    public static MonitoredService register(
            UUID projectId,
            String name,
            String description,
            ServiceEnvironment environment,
            String technologyStack,
            String serviceVersion,
            UUID createdBy,
            Instant now
    ) {
        String validName = validateName(name);
        return new MonitoredService(
                ServiceId.generate(),
                projectId,
                validName,
                generateSlug(validName),
                description,
                environment,
                technologyStack,
                serviceVersion,
                ServiceStatus.ACTIVE,
                createdBy,
                now,
                now,
                null,
                null
        );
    }

    public static MonitoredService reconstitute(
            ServiceId id,
            UUID projectId,
            String name,
            String slug,
            String description,
            ServiceEnvironment environment,
            String technologyStack,
            String serviceVersion,
            ServiceStatus status,
            UUID createdBy,
            Instant createdAt,
            Instant updatedAt,
            Instant archivedAt,
            Long version
    ) {
        return new MonitoredService(
                id, projectId, name, slug, description, environment,
                technologyStack, serviceVersion, status, createdBy,
                createdAt, updatedAt, archivedAt, version
        );
    }

    public void updateConfiguration(
            String name,
            String description,
            String technologyStack,
            String serviceVersion,
            Instant now
    ) {
        if (status == ServiceStatus.ARCHIVED) {
            throw new InvalidServiceStatusException("Archived services cannot be updated");
        }
        if (name != null) {
            this.name = validateName(name);
        }
        if (description != null) {
            this.description = trimToNull(description);
        }
        if (technologyStack != null) {
            this.technologyStack = validateOptional(technologyStack, 150, "Technology stack");
        }
        if (serviceVersion != null) {
            this.serviceVersion = validateOptional(serviceVersion, 100, "Service version");
        }
        this.updatedAt = Objects.requireNonNull(now, "updatedAt must not be null");
    }

    public void disable(Instant now) {
        if (status != ServiceStatus.ACTIVE) {
            throw new InvalidServiceStatusException("Only ACTIVE services can be disabled");
        }
        this.status = ServiceStatus.DISABLED;
        this.updatedAt = Objects.requireNonNull(now, "updatedAt must not be null");
    }

    public void enable(Instant now) {
        if (status != ServiceStatus.DISABLED) {
            throw new InvalidServiceStatusException("Only DISABLED services can be enabled");
        }
        this.status = ServiceStatus.ACTIVE;
        this.updatedAt = Objects.requireNonNull(now, "updatedAt must not be null");
    }

    public void archive(Instant now) {
        if (status == ServiceStatus.ARCHIVED) {
            throw new InvalidServiceStatusException("Service is already archived");
        }
        this.status = ServiceStatus.ARCHIVED;
        this.archivedAt = Objects.requireNonNull(now, "archivedAt must not be null");
        this.updatedAt = now;
    }

    public void ensureActive() {
        if (status != ServiceStatus.ACTIVE) {
            throw new InvalidServiceStatusException("Operation requires an ACTIVE service; current status is " + status);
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
            throw new InvalidServiceInputException("Service name must not be blank");
        }
        String trimmed = name.trim();
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new InvalidServiceInputException("Service name must not exceed " + MAX_NAME_LENGTH + " characters");
        }
        return trimmed;
    }

    private static String validateSlug(String slug) {
        if (slug == null || slug.isBlank() || slug.length() < 2 || slug.length() > MAX_SLUG_LENGTH
                || !VALID_SLUG.matcher(slug).matches()) {
            throw new InvalidServiceInputException("Service slug must contain at least 2 alphanumeric characters");
        }
        return slug;
    }

    private static String validateOptional(String value, int maxLen, String field) {
        String trimmed = trimToNull(value);
        if (trimmed != null && trimmed.length() > maxLen) {
            throw new InvalidServiceInputException(field + " must not exceed " + maxLen + " characters");
        }
        return trimmed;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public ServiceId getId() {
        return id;
    }

    public UUID getProjectId() {
        return projectId;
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

    public ServiceEnvironment getEnvironment() {
        return environment;
    }

    public String getTechnologyStack() {
        return technologyStack;
    }

    public String getServiceVersion() {
        return serviceVersion;
    }

    public ServiceStatus getStatus() {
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
