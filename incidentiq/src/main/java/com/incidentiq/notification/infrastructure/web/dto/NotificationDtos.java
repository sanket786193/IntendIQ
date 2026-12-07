package com.incidentiq.notification.infrastructure.web.dto;

import com.incidentiq.notification.application.port.in.ManageNotificationsUseCase.DeliveryDetailsResult;
import com.incidentiq.notification.domain.model.Notification;
import com.incidentiq.notification.domain.model.NotificationChannel;
import com.incidentiq.notification.domain.model.NotificationDelivery;
import com.incidentiq.notification.domain.model.NotificationDeliveryAttempt;
import com.incidentiq.notification.domain.model.NotificationPreference;
import com.incidentiq.notification.domain.model.NotificationSeverity;
import com.incidentiq.notification.domain.model.ProjectNotificationIntegration;
import com.incidentiq.notification.domain.service.NotificationContentSanitizer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class NotificationDtos {

    private NotificationDtos() {
    }

    public record NotificationResponse(
            UUID id,
            UUID projectId,
            String eventType,
            UUID sourceEventId,
            String resourceType,
            UUID resourceId,
            UUID incidentId,
            String severity,
            String title,
            String summary,
            String actionUrl,
            Map<String, Object> payload,
            String readStatus,
            Instant readAt,
            Instant createdAt
    ) {
        public static NotificationResponse from(Notification n) {
            return new NotificationResponse(
                    n.getId(), n.getProjectId(), n.getEventType(), n.getSourceEventId(),
                    n.getResourceType(), n.getResourceId(), n.getIncidentId(),
                    n.getSeverity().name(), n.getTitle(), n.getSummary(), n.getActionUrl(),
                    n.getPayload(), n.getReadStatus().name(), n.getReadAt(), n.getCreatedAt()
            );
        }
    }

    public record UnreadCountResponse(long unreadCount) {
    }

    public record UpdatePreferenceRequest(
            @NotNull Set<String> enabledChannels,
            Set<String> subscribedEventTypes,
            @NotBlank String minimumSeverity,
            boolean quietHoursEnabled,
            @Size(max = 5) String quietHoursStart,
            @Size(max = 5) String quietHoursEnd,
            @Size(max = 64) String timezoneId,
            boolean criticalBypassQuietHours
    ) {
    }

    public record PreferenceResponse(
            UUID id,
            UUID userId,
            UUID projectId,
            Set<String> enabledChannels,
            Set<String> subscribedEventTypes,
            String minimumSeverity,
            boolean quietHoursEnabled,
            String quietHoursStart,
            String quietHoursEnd,
            String timezoneId,
            boolean criticalBypassQuietHours,
            Instant updatedAt,
            long version
    ) {
        public static PreferenceResponse from(NotificationPreference p) {
            return new PreferenceResponse(
                    p.getId(), p.getUserId(), p.getProjectId(),
                    p.getEnabledChannels().stream().map(NotificationChannel::name).collect(java.util.stream.Collectors.toSet()),
                    p.getSubscribedEventTypes(),
                    p.getMinimumSeverity().name(),
                    p.isQuietHoursEnabled(),
                    p.getQuietHoursStartHhmm(),
                    p.getQuietHoursEndHhmm(),
                    p.getTimezoneId(),
                    p.isCriticalBypassQuietHours(),
                    p.getUpdatedAt(),
                    p.getVersion()
            );
        }
    }

    public record CreateIntegrationRequest(
            @NotBlank String channelType,
            @NotBlank @Size(max = 120) String name,
            @NotBlank @Size(max = 512) String targetUrl,
            @Size(max = 256) String signingSecret,
            Set<String> subscribedEventTypes,
            String minimumSeverity,
            Boolean enabled
    ) {
    }

    public record UpdateIntegrationRequest(
            @Size(max = 120) String name,
            @Size(max = 512) String targetUrl,
            @Size(max = 256) String signingSecret,
            Set<String> subscribedEventTypes,
            String minimumSeverity,
            Boolean enabled,
            Long expectedVersion
    ) {
    }

    public record IntegrationResponse(
            UUID id,
            UUID projectId,
            String channelType,
            String name,
            String maskedTargetUrl,
            boolean signingSecretConfigured,
            Set<String> subscribedEventTypes,
            String minimumSeverity,
            boolean enabled,
            Instant createdAt,
            Instant updatedAt,
            long version
    ) {
        public static IntegrationResponse from(ProjectNotificationIntegration i, String decryptedUrl) {
            return new IntegrationResponse(
                    i.getId(),
                    i.getProjectId(),
                    i.getChannelType().name(),
                    i.getName(),
                    NotificationContentSanitizer.maskUrlForDisplay(decryptedUrl),
                    i.getSigningSecretCipher() != null && !i.getSigningSecretCipher().isBlank(),
                    i.getSubscribedEventTypes(),
                    i.getMinimumSeverity().name(),
                    i.isEnabled(),
                    i.getCreatedAt(),
                    i.getUpdatedAt(),
                    i.getVersion()
            );
        }
    }

    public record DeliveryResponse(
            UUID id,
            UUID projectId,
            UUID notificationId,
            UUID integrationId,
            String eventType,
            UUID sourceEventId,
            String channelType,
            String destinationMasked,
            String subject,
            String status,
            int attemptCount,
            int maxAttempts,
            Instant nextAttemptAt,
            String lastErrorCode,
            String lastErrorSummary,
            Instant sentAt,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static DeliveryResponse from(NotificationDelivery d) {
            return new DeliveryResponse(
                    d.getId(), d.getProjectId(), d.getNotificationId(), d.getIntegrationId(),
                    d.getEventType(), d.getSourceEventId(), d.getChannelType().name(),
                    d.getDestinationMasked(), d.getSubject(), d.getStatus().name(),
                    d.getAttemptCount(), d.getMaxAttempts(), d.getNextAttemptAt(),
                    d.getLastErrorCode(), d.getLastErrorSummary(),
                    d.getSentAt(), d.getCreatedAt(), d.getUpdatedAt()
            );
        }
    }

    public record DeliveryDetailsResponse(
            DeliveryResponse delivery,
            List<NotificationDeliveryAttempt> attempts
    ) {
        public static DeliveryDetailsResponse from(DeliveryDetailsResult res) {
            return new DeliveryDetailsResponse(DeliveryResponse.from(res.delivery()), res.attempts());
        }
    }

    public static NotificationSeverity parseSeverityOrDefault(String raw, NotificationSeverity fallback) {
        return (raw == null || raw.isBlank()) ? fallback : NotificationSeverity.fromString(raw);
    }
}
