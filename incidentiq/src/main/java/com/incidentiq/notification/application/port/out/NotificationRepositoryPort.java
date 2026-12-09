package com.incidentiq.notification.application.port.out;

import com.incidentiq.notification.domain.model.Notification;
import com.incidentiq.notification.domain.model.NotificationDelivery;
import com.incidentiq.notification.domain.model.NotificationDeliveryAttempt;
import com.incidentiq.notification.domain.model.NotificationPreference;
import com.incidentiq.notification.domain.model.NotificationReadStatus;
import com.incidentiq.notification.domain.model.ProjectNotificationIntegration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepositoryPort {

    boolean insertNotificationIgnoreConflict(Notification notification);

    List<Notification> findUserNotifications(
            UUID userId, UUID projectIdFilter, NotificationReadStatus statusFilter, int page, int size
    );

    long countUserNotifications(UUID userId, UUID projectIdFilter, NotificationReadStatus statusFilter);

    long countUnreadNotifications(UUID userId, UUID projectIdFilter);

    Optional<Notification> findNotificationByIdForUser(UUID notificationId, UUID userId);

    boolean markNotificationRead(UUID notificationId, UUID userId, Instant readAt);

    int markAllNotificationsRead(UUID userId, UUID projectIdFilter, Instant readAt);

    Optional<NotificationPreference> findPreference(UUID userId, UUID projectId);

    NotificationPreference upsertPreference(NotificationPreference preference);

    ProjectNotificationIntegration saveIntegration(ProjectNotificationIntegration integration);

    boolean updateIntegrationWithExpectedVersion(ProjectNotificationIntegration integration, long expectedVersion);

    Optional<ProjectNotificationIntegration> findIntegrationById(UUID projectId, UUID integrationId);

    List<ProjectNotificationIntegration> findIntegrationsByProject(UUID projectId);

    boolean deleteIntegration(UUID projectId, UUID integrationId);

    boolean insertDeliveryIgnoreConflict(NotificationDelivery delivery);

    Optional<NotificationDelivery> findDeliveryById(UUID projectId, UUID deliveryId);

    List<NotificationDelivery> findDeliveriesByProject(UUID projectId, int page, int size);

    long countDeliveriesByProject(UUID projectId);

    List<NotificationDelivery> claimPendingBatch(String workerId, UUID token, Instant now, Instant leaseUntil, int limit);

    Optional<NotificationDelivery> claimSpecificDelivery(UUID deliveryId, String workerId, UUID token, Instant now, Instant leaseUntil);

    int recoverExpiredLeases(Instant now, Instant nextAttemptAt, int limit);

    boolean updateDeliveryWithLeaseCheck(NotificationDelivery delivery, UUID expectedToken, long expectedVersion);

    boolean updateDeliveryWithExpectedVersion(NotificationDelivery delivery, long expectedVersion);

    void insertDeliveryAttempt(NotificationDeliveryAttempt attempt);

    List<NotificationDeliveryAttempt> findAttemptsByDeliveryId(UUID deliveryId);
}
