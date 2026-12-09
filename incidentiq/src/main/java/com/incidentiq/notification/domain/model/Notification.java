package com.incidentiq.notification.domain.model;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class Notification {

    private final UUID id;
    private final UUID projectId;
    private final UUID recipientUserId;
    private final String eventType;
    private final UUID sourceEventId;
    private final String resourceType;
    private final UUID resourceId;
    private final UUID incidentId;
    private final NotificationSeverity severity;
    private final String title;
    private final String summary;
    private final String actionUrl;
    private final Map<String, Object> payload;
    private NotificationReadStatus readStatus;
    private Instant readAt;
    private final Instant createdAt;

    public Notification(
            UUID id,
            UUID projectId,
            UUID recipientUserId,
            String eventType,
            UUID sourceEventId,
            String resourceType,
            UUID resourceId,
            UUID incidentId,
            NotificationSeverity severity,
            String title,
            String summary,
            String actionUrl,
            Map<String, Object> payload,
            NotificationReadStatus readStatus,
            Instant readAt,
            Instant createdAt
    ) {
        this.id = Objects.requireNonNull(id);
        this.projectId = Objects.requireNonNull(projectId);
        this.recipientUserId = Objects.requireNonNull(recipientUserId);
        this.eventType = Objects.requireNonNull(eventType);
        this.sourceEventId = Objects.requireNonNull(sourceEventId);
        this.resourceType = Objects.requireNonNull(resourceType);
        this.resourceId = Objects.requireNonNull(resourceId);
        this.incidentId = incidentId;
        this.severity = severity != null ? severity : NotificationSeverity.MEDIUM;
        this.title = Objects.requireNonNull(title);
        this.summary = Objects.requireNonNull(summary);
        this.actionUrl = Objects.requireNonNull(actionUrl);
        this.payload = payload != null ? Map.copyOf(payload) : Map.of();
        this.readStatus = readStatus != null ? readStatus : NotificationReadStatus.UNREAD;
        this.readAt = readAt;
        this.createdAt = Objects.requireNonNull(createdAt);
    }

    public boolean markRead(Instant now) {
        if (this.readStatus == NotificationReadStatus.READ) {
            return false;
        }
        this.readStatus = NotificationReadStatus.READ;
        this.readAt = now;
        return true;
    }

    public UUID getId() { return id; }
    public UUID getProjectId() { return projectId; }
    public UUID getRecipientUserId() { return recipientUserId; }
    public String getEventType() { return eventType; }
    public UUID getSourceEventId() { return sourceEventId; }
    public String getResourceType() { return resourceType; }
    public UUID getResourceId() { return resourceId; }
    public UUID getIncidentId() { return incidentId; }
    public NotificationSeverity getSeverity() { return severity; }
    public String getTitle() { return title; }
    public String getSummary() { return summary; }
    public String getActionUrl() { return actionUrl; }
    public Map<String, Object> getPayload() { return payload; }
    public NotificationReadStatus getReadStatus() { return readStatus; }
    public Instant getReadAt() { return readAt; }
    public Instant getCreatedAt() { return createdAt; }
}
