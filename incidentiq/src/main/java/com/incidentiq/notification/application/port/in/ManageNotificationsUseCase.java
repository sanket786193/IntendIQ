package com.incidentiq.notification.application.port.in;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.notification.domain.model.Notification;
import com.incidentiq.notification.domain.model.NotificationChannel;
import com.incidentiq.notification.domain.model.NotificationDelivery;
import com.incidentiq.notification.domain.model.NotificationDeliveryAttempt;
import com.incidentiq.notification.domain.model.NotificationPreference;
import com.incidentiq.notification.domain.model.NotificationReadStatus;
import com.incidentiq.notification.domain.model.NotificationSeverity;
import com.incidentiq.notification.domain.model.ProjectNotificationIntegration;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface ManageNotificationsUseCase {

    PagedResponse<Notification> listUserNotifications(
            UUID userId, UUID projectIdFilter, NotificationReadStatus statusFilter, int page, int size
    );

    long countUnreadNotifications(UUID userId, UUID projectIdFilter);

    Notification markNotificationRead(UUID notificationId, UUID userId);

    int markAllNotificationsRead(UUID userId, UUID projectIdFilter);

    NotificationPreference getPreference(UUID userId, UUID projectId);

    NotificationPreference updatePreference(UpdatePreferenceCommand command);

    List<ProjectNotificationIntegration> listIntegrations(UUID projectId, UUID actingUserId);

    ProjectNotificationIntegration createIntegration(CreateIntegrationCommand command);

    ProjectNotificationIntegration updateIntegration(UpdateIntegrationCommand command);

    void deleteIntegration(UUID projectId, UUID integrationId, UUID actingUserId);

    PagedResponse<NotificationDelivery> listDeliveries(UUID projectId, UUID actingUserId, int page, int size);

    DeliveryDetailsResult getDeliveryDetails(UUID projectId, UUID deliveryId, UUID actingUserId);

    NotificationDelivery retryDelivery(UUID projectId, UUID deliveryId, UUID actingUserId);

    record UpdatePreferenceCommand(
            UUID userId,
            UUID projectId,
            Set<NotificationChannel> enabledChannels,
            Set<String> subscribedEventTypes,
            NotificationSeverity minimumSeverity,
            boolean quietHoursEnabled,
            String quietHoursStartHhmm,
            String quietHoursEndHhmm,
            String timezoneId,
            boolean criticalBypassQuietHours
    ) {
    }

    record CreateIntegrationCommand(
            UUID projectId,
            UUID actingUserId,
            NotificationChannel channelType,
            String name,
            String targetUrl,
            String signingSecret,
            Set<String> subscribedEventTypes,
            NotificationSeverity minimumSeverity,
            boolean enabled
    ) {
    }

    record UpdateIntegrationCommand(
            UUID projectId,
            UUID integrationId,
            UUID actingUserId,
            String name,
            String targetUrl,
            String signingSecret,
            Set<String> subscribedEventTypes,
            NotificationSeverity minimumSeverity,
            boolean enabled,
            Long expectedVersion
    ) {
    }

    record DeliveryDetailsResult(
            NotificationDelivery delivery,
            List<NotificationDeliveryAttempt> attempts
    ) {
    }
}
