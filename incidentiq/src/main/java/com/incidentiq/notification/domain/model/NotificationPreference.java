package com.incidentiq.notification.domain.model;

import com.incidentiq.notification.domain.service.QuietHoursEvaluator;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class NotificationPreference {

    public static final Set<String> DEFAULT_EVENT_TYPES = Set.of(
            "INCIDENT_CREATED",
            "INCIDENT_ASSIGNED",
            "INCIDENT_SEVERITY_CHANGED",
            "INCIDENT_RESOLVED",
            "INCIDENT_REOPENED",
            "ANALYSIS_COMPLETED",
            "ANALYSIS_FAILED",
            "KNOWLEDGE_INDEXING_COMPLETED",
            "KNOWLEDGE_INDEXING_FAILED"
    );

    private final UUID id;
    private final UUID userId;
    private final UUID projectId;
    private Set<NotificationChannel> enabledChannels;
    private Set<String> subscribedEventTypes;
    private NotificationSeverity minimumSeverity;
    private boolean quietHoursEnabled;
    private String quietHoursStartHhmm;
    private String quietHoursEndHhmm;
    private String timezoneId;
    private boolean criticalBypassQuietHours;
    private final Instant createdAt;
    private Instant updatedAt;
    private long version;

    public NotificationPreference(
            UUID id,
            UUID userId,
            UUID projectId,
            Set<NotificationChannel> enabledChannels,
            Set<String> subscribedEventTypes,
            NotificationSeverity minimumSeverity,
            boolean quietHoursEnabled,
            String quietHoursStartHhmm,
            String quietHoursEndHhmm,
            String timezoneId,
            boolean criticalBypassQuietHours,
            Instant createdAt,
            Instant updatedAt,
            long version
    ) {
        this.id = Objects.requireNonNull(id);
        this.userId = Objects.requireNonNull(userId);
        this.projectId = projectId;
        this.enabledChannels = enabledChannels != null && !enabledChannels.isEmpty()
                ? EnumSet.copyOf(enabledChannels)
                : EnumSet.noneOf(NotificationChannel.class);
        this.subscribedEventTypes = subscribedEventTypes != null ? Set.copyOf(subscribedEventTypes) : DEFAULT_EVENT_TYPES;
        this.minimumSeverity = minimumSeverity != null ? minimumSeverity : NotificationSeverity.LOW;
        this.quietHoursEnabled = quietHoursEnabled;
        this.quietHoursStartHhmm = quietHoursStartHhmm;
        this.quietHoursEndHhmm = quietHoursEndHhmm;
        this.timezoneId = timezoneId == null || timezoneId.isBlank() ? "UTC" : timezoneId;
        this.criticalBypassQuietHours = criticalBypassQuietHours;
        this.createdAt = Objects.requireNonNull(createdAt);
        this.updatedAt = Objects.requireNonNull(updatedAt);
        this.version = version;
    }

    public static NotificationPreference defaultFor(UUID userId, UUID projectId, Instant now) {
        return new NotificationPreference(
                UUID.randomUUID(),
                userId,
                projectId,
                EnumSet.of(NotificationChannel.IN_APP, NotificationChannel.EMAIL),
                DEFAULT_EVENT_TYPES,
                NotificationSeverity.LOW,
                false,
                "22:00",
                "07:00",
                "UTC",
                true,
                now,
                now,
                0L
        );
    }

    public boolean shouldReceiveEvent(String eventType, NotificationSeverity severity) {
        if (!subscribedEventTypes.isEmpty() && !subscribedEventTypes.contains(eventType)) {
            return false;
        }
        return severity.meetsMinimum(minimumSeverity);
    }

    public boolean isSuppressedByQuietHours(NotificationChannel channel, NotificationSeverity severity, Instant now) {
        if (channel == NotificationChannel.IN_APP) {
            // In-app inbox items remain visible even during quiet hours; external alerts pause.
            return false;
        }
        if (criticalBypassQuietHours && severity == NotificationSeverity.CRITICAL) {
            return false;
        }
        return QuietHoursEvaluator.isWithinQuietHours(
                quietHoursEnabled, quietHoursStartHhmm, quietHoursEndHhmm, timezoneId, now
        );
    }

    public void update(
            Set<NotificationChannel> channels,
            Set<String> eventTypes,
            NotificationSeverity minimumSeverity,
            boolean quietHoursEnabled,
            String quietHoursStartHhmm,
            String quietHoursEndHhmm,
            String timezoneId,
            boolean criticalBypassQuietHours,
            Instant now
    ) {
        QuietHoursEvaluator.validateConfiguration(quietHoursEnabled, quietHoursStartHhmm, quietHoursEndHhmm, timezoneId);
        this.enabledChannels = channels != null && !channels.isEmpty()
                ? EnumSet.copyOf(channels)
                : EnumSet.noneOf(NotificationChannel.class);
        this.subscribedEventTypes = eventTypes != null ? Set.copyOf(eventTypes) : DEFAULT_EVENT_TYPES;
        this.minimumSeverity = minimumSeverity != null ? minimumSeverity : NotificationSeverity.LOW;
        this.quietHoursEnabled = quietHoursEnabled;
        this.quietHoursStartHhmm = quietHoursStartHhmm;
        this.quietHoursEndHhmm = quietHoursEndHhmm;
        this.timezoneId = timezoneId == null || timezoneId.isBlank() ? "UTC" : timezoneId.trim();
        this.criticalBypassQuietHours = criticalBypassQuietHours;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getProjectId() { return projectId; }
    public Set<NotificationChannel> getEnabledChannels() { return enabledChannels; }
    public Set<String> getSubscribedEventTypes() { return subscribedEventTypes; }
    public NotificationSeverity getMinimumSeverity() { return minimumSeverity; }
    public boolean isQuietHoursEnabled() { return quietHoursEnabled; }
    public String getQuietHoursStartHhmm() { return quietHoursStartHhmm; }
    public String getQuietHoursEndHhmm() { return quietHoursEndHhmm; }
    public String getTimezoneId() { return timezoneId; }
    public boolean isCriticalBypassQuietHours() { return criticalBypassQuietHours; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
    public void incrementVersion() { this.version++; }
}
