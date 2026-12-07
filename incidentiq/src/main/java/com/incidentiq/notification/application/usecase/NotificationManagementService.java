package com.incidentiq.notification.application.usecase;

import com.incidentiq.audit.application.port.in.RecordResourceAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.notification.application.port.in.ManageNotificationsUseCase;
import com.incidentiq.notification.application.port.out.NotificationConfigPort;
import com.incidentiq.notification.application.port.out.NotificationRepositoryPort;
import com.incidentiq.notification.application.port.out.SecretCipherPort;
import com.incidentiq.notification.domain.exception.NotificationConflictException;
import com.incidentiq.notification.domain.exception.NotificationNotFoundException;
import com.incidentiq.notification.domain.exception.NotificationValidationException;
import com.incidentiq.notification.domain.model.Notification;
import com.incidentiq.notification.domain.model.NotificationChannel;
import com.incidentiq.notification.domain.model.NotificationDelivery;
import com.incidentiq.notification.domain.model.NotificationDeliveryAttempt;
import com.incidentiq.notification.domain.model.NotificationPreference;
import com.incidentiq.notification.domain.model.NotificationReadStatus;
import com.incidentiq.notification.domain.model.ProjectNotificationIntegration;
import com.incidentiq.notification.domain.service.NotificationContentSanitizer;
import com.incidentiq.notification.domain.service.WebhookUrlValidator;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.application.result.ProjectAccessContext;
import com.incidentiq.project.domain.exception.ProjectArchivedException;
import com.incidentiq.project.domain.model.ProjectPermission;
import com.incidentiq.project.domain.model.ProjectStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationManagementService implements ManageNotificationsUseCase {

    private final NotificationRepositoryPort repository;
    private final ProjectAccessPort projectAccessPort;
    private final SecretCipherPort secretCipher;
    private final NotificationConfigPort config;
    private final RecordResourceAuditUseCase auditUseCase;
    private final Clock clock;

    public NotificationManagementService(
            NotificationRepositoryPort repository,
            ProjectAccessPort projectAccessPort,
            SecretCipherPort secretCipher,
            NotificationConfigPort config,
            RecordResourceAuditUseCase auditUseCase,
            Clock clock
    ) {
        this.repository = repository;
        this.projectAccessPort = projectAccessPort;
        this.secretCipher = secretCipher;
        this.config = config;
        this.auditUseCase = auditUseCase;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<Notification> listUserNotifications(
            UUID userId, UUID projectIdFilter, NotificationReadStatus statusFilter, int page, int size
    ) {
        if (projectIdFilter != null) {
            projectAccessPort.requireAccess(projectIdFilter, userId, ProjectPermission.VIEW_NOTIFICATIONS);
        }
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 50);
        List<Notification> items = repository.findUserNotifications(userId, projectIdFilter, statusFilter, safePage, safeSize);
        long total = repository.countUserNotifications(userId, projectIdFilter, statusFilter);
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / safeSize);
        return new PagedResponse<>(items, safePage, safeSize, total, totalPages, safePage == 0, safePage + 1 >= totalPages);
    }

    @Override
    @Transactional(readOnly = true)
    public long countUnreadNotifications(UUID userId, UUID projectIdFilter) {
        if (projectIdFilter != null) {
            projectAccessPort.requireAccess(projectIdFilter, userId, ProjectPermission.VIEW_NOTIFICATIONS);
        }
        return repository.countUnreadNotifications(userId, projectIdFilter);
    }

    @Override
    @Transactional
    public Notification markNotificationRead(UUID notificationId, UUID userId) {
        Notification notification = repository.findNotificationByIdForUser(notificationId, userId)
                .orElseThrow(() -> new NotificationNotFoundException("Notification not found"));
        Instant now = Instant.now(clock);
        if (notification.markRead(now)) {
            repository.markNotificationRead(notificationId, userId, now);
        }
        return notification;
    }

    @Override
    @Transactional
    public int markAllNotificationsRead(UUID userId, UUID projectIdFilter) {
        if (projectIdFilter != null) {
            projectAccessPort.requireAccess(projectIdFilter, userId, ProjectPermission.VIEW_NOTIFICATIONS);
        }
        return repository.markAllNotificationsRead(userId, projectIdFilter, Instant.now(clock));
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationPreference getPreference(UUID userId, UUID projectId) {
        if (projectId != null) {
            projectAccessPort.requireAccess(projectId, userId, ProjectPermission.VIEW_NOTIFICATIONS);
        }
        Instant now = Instant.now(clock);
        return repository.findPreference(userId, projectId)
                .or(() -> projectId != null ? repository.findPreference(userId, null) : java.util.Optional.empty())
                .orElseGet(() -> NotificationPreference.defaultFor(userId, projectId, now));
    }

    @Override
    @Transactional
    public NotificationPreference updatePreference(UpdatePreferenceCommand cmd) {
        if (cmd.projectId() != null) {
            projectAccessPort.requireAccess(cmd.projectId(), cmd.userId(), ProjectPermission.VIEW_NOTIFICATIONS);
        }
        Instant now = Instant.now(clock);
        NotificationPreference pref = repository.findPreference(cmd.userId(), cmd.projectId())
                .orElseGet(() -> NotificationPreference.defaultFor(cmd.userId(), cmd.projectId(), now));
        pref.update(
                cmd.enabledChannels(),
                cmd.subscribedEventTypes(),
                cmd.minimumSeverity(),
                cmd.quietHoursEnabled(),
                cmd.quietHoursStartHhmm(),
                cmd.quietHoursEndHhmm(),
                cmd.timezoneId(),
                cmd.criticalBypassQuietHours(),
                now
        );
        NotificationPreference saved = repository.upsertPreference(pref);
        if (cmd.projectId() != null) {
            auditUseCase.record(
                    cmd.userId(), cmd.projectId(), null,
                    ResourceAuditAction.NOTIFICATION_PREFERENCES_UPDATED, "NOTIFICATION_PREFERENCE", saved.getId(),
                    AuditOutcome.SUCCESS, Map.of("channels", saved.getEnabledChannels().toString())
            );
        }
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectNotificationIntegration> listIntegrations(UUID projectId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.MANAGE_NOTIFICATION_SETTINGS);
        return repository.findIntegrationsByProject(projectId);
    }

    @Override
    @Transactional
    public ProjectNotificationIntegration createIntegration(CreateIntegrationCommand cmd) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                cmd.projectId(), cmd.actingUserId(), ProjectPermission.MANAGE_NOTIFICATION_SETTINGS
        );
        ensureProjectActive(access);
        if (cmd.channelType() != NotificationChannel.SLACK && cmd.channelType() != NotificationChannel.WEBHOOK) {
            throw new NotificationValidationException("Integration channel must be SLACK or WEBHOOK");
        }
        WebhookUrlValidator.validateAndParse(cmd.targetUrl(), config.isWebhookAllowPrivateTargets(), true);
        if (cmd.channelType() == NotificationChannel.WEBHOOK
                && (cmd.signingSecret() == null || cmd.signingSecret().isBlank())) {
            throw new NotificationValidationException("signingSecret is required for WEBHOOK integrations");
        }

        Instant now = Instant.now(clock);
        ProjectNotificationIntegration integration = new ProjectNotificationIntegration(
                UUID.randomUUID(),
                cmd.projectId(),
                cmd.channelType(),
                NotificationContentSanitizer.singleLine(cmd.name(), 120),
                secretCipher.encrypt(cmd.targetUrl().trim()),
                cmd.signingSecret() != null && !cmd.signingSecret().isBlank()
                        ? secretCipher.encrypt(cmd.signingSecret().trim())
                        : null,
                cmd.subscribedEventTypes(),
                cmd.minimumSeverity(),
                cmd.enabled(),
                cmd.actingUserId(),
                now,
                now,
                0L
        );
        ProjectNotificationIntegration saved = repository.saveIntegration(integration);
        auditUseCase.record(
                cmd.actingUserId(), cmd.projectId(), null,
                ResourceAuditAction.NOTIFICATION_INTEGRATION_CREATED, "NOTIFICATION_INTEGRATION", saved.getId(),
                AuditOutcome.SUCCESS, Map.of("channelType", saved.getChannelType().name(), "name", saved.getName())
        );
        return saved;
    }

    @Override
    @Transactional
    public ProjectNotificationIntegration updateIntegration(UpdateIntegrationCommand cmd) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                cmd.projectId(), cmd.actingUserId(), ProjectPermission.MANAGE_NOTIFICATION_SETTINGS
        );
        ensureProjectActive(access);
        ProjectNotificationIntegration existing = repository.findIntegrationById(cmd.projectId(), cmd.integrationId())
                .orElseThrow(() -> new NotificationNotFoundException("Notification integration not found"));

        if (cmd.expectedVersion() != null && !cmd.expectedVersion().equals(existing.getVersion())) {
            throw new NotificationConflictException("Notification integration was modified concurrently");
        }

        String encryptedUrl = null;
        if (cmd.targetUrl() != null && !cmd.targetUrl().isBlank()) {
            WebhookUrlValidator.validateAndParse(cmd.targetUrl(), config.isWebhookAllowPrivateTargets(), true);
            encryptedUrl = secretCipher.encrypt(cmd.targetUrl().trim());
        }
        String encryptedSecret = (cmd.signingSecret() != null && !cmd.signingSecret().isBlank())
                ? secretCipher.encrypt(cmd.signingSecret().trim())
                : null;

        long expectedVer = existing.getVersion();
        existing.update(
                cmd.name() != null ? NotificationContentSanitizer.singleLine(cmd.name(), 120) : null,
                encryptedUrl,
                encryptedSecret,
                cmd.subscribedEventTypes(),
                cmd.minimumSeverity(),
                cmd.enabled(),
                Instant.now(clock)
        );
        if (!repository.updateIntegrationWithExpectedVersion(existing, expectedVer)) {
            throw new NotificationConflictException("Concurrent update conflict on notification integration");
        }
        auditUseCase.record(
                cmd.actingUserId(), cmd.projectId(), null,
                ResourceAuditAction.NOTIFICATION_INTEGRATION_UPDATED, "NOTIFICATION_INTEGRATION", existing.getId(),
                AuditOutcome.SUCCESS, Map.of("enabled", existing.isEnabled())
        );
        return existing;
    }

    @Override
    @Transactional
    public void deleteIntegration(UUID projectId, UUID integrationId, UUID actingUserId) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.MANAGE_NOTIFICATION_SETTINGS
        );
        ensureProjectActive(access);
        if (!repository.deleteIntegration(projectId, integrationId)) {
            throw new NotificationNotFoundException("Notification integration not found");
        }
        auditUseCase.record(
                actingUserId, projectId, null,
                ResourceAuditAction.NOTIFICATION_INTEGRATION_DELETED, "NOTIFICATION_INTEGRATION", integrationId,
                AuditOutcome.SUCCESS, Map.of()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResponse<NotificationDelivery> listDeliveries(UUID projectId, UUID actingUserId, int page, int size) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.MANAGE_NOTIFICATION_SETTINGS);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 50);
        List<NotificationDelivery> items = repository.findDeliveriesByProject(projectId, safePage, safeSize);
        long total = repository.countDeliveriesByProject(projectId);
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / safeSize);
        return new PagedResponse<>(items, safePage, safeSize, total, totalPages, safePage == 0, safePage + 1 >= totalPages);
    }

    @Override
    @Transactional(readOnly = true)
    public DeliveryDetailsResult getDeliveryDetails(UUID projectId, UUID deliveryId, UUID actingUserId) {
        projectAccessPort.requireAccess(projectId, actingUserId, ProjectPermission.MANAGE_NOTIFICATION_SETTINGS);
        NotificationDelivery delivery = repository.findDeliveryById(projectId, deliveryId)
                .orElseThrow(() -> new NotificationNotFoundException("Notification delivery not found"));
        List<NotificationDeliveryAttempt> attempts = repository.findAttemptsByDeliveryId(deliveryId);
        return new DeliveryDetailsResult(delivery, attempts);
    }

    @Override
    @Transactional
    public NotificationDelivery retryDelivery(UUID projectId, UUID deliveryId, UUID actingUserId) {
        ProjectAccessContext access = projectAccessPort.requireAccess(
                projectId, actingUserId, ProjectPermission.MANAGE_NOTIFICATION_SETTINGS
        );
        ensureProjectActive(access);
        NotificationDelivery delivery = repository.findDeliveryById(projectId, deliveryId)
                .orElseThrow(() -> new NotificationNotFoundException("Notification delivery not found"));
        long ver = delivery.getVersion();
        try {
            delivery.requestManualRetry(Instant.now(clock));
        } catch (IllegalStateException ex) {
            throw new NotificationConflictException(ex.getMessage());
        }
        if (!repository.updateDeliveryWithExpectedVersion(delivery, ver)) {
            throw new NotificationConflictException("Notification delivery modified concurrently");
        }
        auditUseCase.record(
                actingUserId, projectId, null,
                ResourceAuditAction.NOTIFICATION_DELIVERY_RETRIED, "NOTIFICATION_DELIVERY", deliveryId,
                AuditOutcome.SUCCESS, Map.of("channel", delivery.getChannelType().name())
        );
        return delivery;
    }

    private void ensureProjectActive(ProjectAccessContext access) {
        if (access.projectStatus() == ProjectStatus.ARCHIVED) {
            throw new ProjectArchivedException("Archived projects cannot modify notification configuration");
        }
    }
}
