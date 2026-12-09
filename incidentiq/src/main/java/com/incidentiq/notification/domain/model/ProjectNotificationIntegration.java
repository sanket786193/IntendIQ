package com.incidentiq.notification.domain.model;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class ProjectNotificationIntegration {

    private final UUID id;
    private final UUID projectId;
    private final NotificationChannel channelType;
    private String name;
    private String targetUrlCipher;
    private String signingSecretCipher;
    private Set<String> subscribedEventTypes;
    private NotificationSeverity minimumSeverity;
    private boolean enabled;
    private final UUID createdBy;
    private final Instant createdAt;
    private Instant updatedAt;
    private long version;

    public ProjectNotificationIntegration(
            UUID id,
            UUID projectId,
            NotificationChannel channelType,
            String name,
            String targetUrlCipher,
            String signingSecretCipher,
            Set<String> subscribedEventTypes,
            NotificationSeverity minimumSeverity,
            boolean enabled,
            UUID createdBy,
            Instant createdAt,
            Instant updatedAt,
            long version
    ) {
        if (channelType != NotificationChannel.SLACK && channelType != NotificationChannel.WEBHOOK) {
            throw new IllegalArgumentException("Project integration channelType must be SLACK or WEBHOOK");
        }
        this.id = Objects.requireNonNull(id);
        this.projectId = Objects.requireNonNull(projectId);
        this.channelType = channelType;
        this.name = Objects.requireNonNull(name);
        this.targetUrlCipher = Objects.requireNonNull(targetUrlCipher);
        this.signingSecretCipher = signingSecretCipher;
        this.subscribedEventTypes = subscribedEventTypes != null ? Set.copyOf(subscribedEventTypes) : NotificationPreference.DEFAULT_EVENT_TYPES;
        this.minimumSeverity = minimumSeverity != null ? minimumSeverity : NotificationSeverity.MEDIUM;
        this.enabled = enabled;
        this.createdBy = createdBy;
        this.createdAt = Objects.requireNonNull(createdAt);
        this.updatedAt = Objects.requireNonNull(updatedAt);
        this.version = version;
    }

    public boolean matches(String eventType, NotificationSeverity severity) {
        if (!enabled) {
            return false;
        }
        if (!subscribedEventTypes.isEmpty() && !subscribedEventTypes.contains(eventType)) {
            return false;
        }
        return severity.meetsMinimum(minimumSeverity);
    }

    public void update(
            String name,
            String targetUrlCipher,
            String signingSecretCipher,
            Set<String> subscribedEventTypes,
            NotificationSeverity minimumSeverity,
            boolean enabled,
            Instant now
    ) {
        if (name != null && !name.isBlank()) {
            this.name = name;
        }
        if (targetUrlCipher != null && !targetUrlCipher.isBlank()) {
            this.targetUrlCipher = targetUrlCipher;
        }
        if (signingSecretCipher != null) {
            this.signingSecretCipher = signingSecretCipher;
        }
        if (subscribedEventTypes != null) {
            this.subscribedEventTypes = Set.copyOf(subscribedEventTypes);
        }
        if (minimumSeverity != null) {
            this.minimumSeverity = minimumSeverity;
        }
        this.enabled = enabled;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getProjectId() { return projectId; }
    public NotificationChannel getChannelType() { return channelType; }
    public String getName() { return name; }
    public String getTargetUrlCipher() { return targetUrlCipher; }
    public String getSigningSecretCipher() { return signingSecretCipher; }
    public Set<String> getSubscribedEventTypes() { return subscribedEventTypes; }
    public NotificationSeverity getMinimumSeverity() { return minimumSeverity; }
    public boolean isEnabled() { return enabled; }
    public UUID getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
    public void incrementVersion() { this.version++; }
}
