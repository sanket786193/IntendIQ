package com.incidentiq.notification.application.usecase;

import com.incidentiq.notification.application.port.in.ProcessNotificationEventUseCase;
import com.incidentiq.notification.application.port.out.NotificationConfigPort;
import com.incidentiq.notification.application.port.out.NotificationEventPublisherPort;
import com.incidentiq.notification.application.port.out.NotificationMetricsPort;
import com.incidentiq.notification.application.port.out.NotificationRepositoryPort;
import com.incidentiq.notification.application.port.out.RealtimeStreamPort;
import com.incidentiq.notification.application.port.out.RealtimeStreamPort.RealtimeStreamEvent;
import com.incidentiq.notification.application.template.NotificationTemplateService;
import com.incidentiq.notification.application.template.NotificationTemplateService.RenderedTemplates;
import com.incidentiq.notification.domain.model.DeliveryStatus;
import com.incidentiq.notification.domain.model.Notification;
import com.incidentiq.notification.domain.model.NotificationChannel;
import com.incidentiq.notification.domain.model.NotificationDelivery;
import com.incidentiq.notification.domain.model.NotificationPreference;
import com.incidentiq.notification.domain.model.NotificationReadStatus;
import com.incidentiq.notification.domain.model.NotificationSeverity;
import com.incidentiq.notification.domain.model.NotificationTriggerEvent;
import com.incidentiq.notification.domain.model.ProjectNotificationIntegration;
import com.incidentiq.notification.domain.service.NotificationContentSanitizer;
import com.incidentiq.project.application.port.in.ProjectAccessPort;
import com.incidentiq.project.application.port.in.ProjectAccessPort.ProjectMemberSummary;
import com.incidentiq.project.domain.model.ProjectRole;
import com.incidentiq.project.domain.model.ProjectStatus;
import com.incidentiq.user.application.port.in.UserLookupPort;
import com.incidentiq.user.application.result.UserIdentityView;
import com.incidentiq.user.domain.model.UserStatus;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Resolves project-scoped recipients, evaluates user/project notification preferences and quiet hours,
 * persists deduplicated in-app notifications and durable channel deliveries, and broadcasts live SSE events.
 */
@Service
public class NotificationRoutingService implements ProcessNotificationEventUseCase {

    private final NotificationRepositoryPort repository;
    private final ProjectAccessPort projectAccessPort;
    private final UserLookupPort userLookupPort;
    private final NotificationTemplateService templateService;
    private final NotificationEventPublisherPort eventPublisher;
    private final RealtimeStreamPort realtimeStreamPort;
    private final NotificationConfigPort config;
    private final NotificationMetricsPort metrics;
    private final Clock clock;

    public NotificationRoutingService(
            NotificationRepositoryPort repository,
            ProjectAccessPort projectAccessPort,
            UserLookupPort userLookupPort,
            NotificationTemplateService templateService,
            NotificationEventPublisherPort eventPublisher,
            RealtimeStreamPort realtimeStreamPort,
            NotificationConfigPort config,
            NotificationMetricsPort metrics,
            Clock clock
    ) {
        this.repository = repository;
        this.projectAccessPort = projectAccessPort;
        this.userLookupPort = userLookupPort;
        this.templateService = templateService;
        this.eventPublisher = eventPublisher;
        this.realtimeStreamPort = realtimeStreamPort;
        this.config = config;
        this.metrics = metrics;
        this.clock = clock;
    }

    @Override
    @Transactional
    public int processTriggerEvent(NotificationTriggerEvent event) {
        if (event == null || event.projectId() == null) {
            return 0;
        }
        Instant now = Instant.now(clock);
        String projectName = projectAccessPort.findProjectName(event.projectId()).orElse(null);

        // Always emit project-scoped real-time SSE update even if notifications pipeline is throttled/filtered
        realtimeStreamPort.publishProjectEvent(event.projectId(), new RealtimeStreamEvent(
                event.sourceEventId().toString(),
                event.eventType(),
                event.projectId(),
                event.incidentId(),
                event.resourceType(),
                event.resourceId(),
                event.severity() != null ? event.severity().name() : NotificationSeverity.MEDIUM.name(),
                NotificationContentSanitizer.singleLine(event.title(), 180),
                event.occurredAt() != null ? event.occurredAt() : now,
                event.attributes() != null ? event.attributes() : Map.of()
        ));

        if (!config.isNotificationsEnabled()) {
            return 0;
        }
        ProjectStatus projectStatus = projectAccessPort.findProjectStatus(event.projectId()).orElse(null);
        if (projectStatus != ProjectStatus.ACTIVE) {
            return 0;
        }

        List<ProjectMemberSummary> members = projectAccessPort.listProjectMemberSummaries(event.projectId());
        if (members.isEmpty()) {
            return 0;
        }
        Map<UUID, UserIdentityView> identities = userLookupPort.findIdentitiesByIds(
                members.stream().map(ProjectMemberSummary::userId).toList()
        );

        NotificationSeverity severity = event.severity() != null ? event.severity() : NotificationSeverity.MEDIUM;
        RenderedTemplates rendered = templateService.render(event, config.appBaseUrl(), projectName);
        int deliveriesCreated = 0;

        for (ProjectMemberSummary member : members) {
            if (!isEligibleRecipient(event, member)) {
                continue;
            }
            UserIdentityView user = identities.get(member.userId());
            if (user == null || user.status() != UserStatus.ACTIVE) {
                continue;
            }

            NotificationPreference pref = resolveEffectivePreference(member.userId(), event.projectId(), now);
            if (!pref.shouldReceiveEvent(event.eventType(), severity)) {
                continue;
            }

            Map<String, Object> payloadMap = new LinkedHashMap<>();
            if (event.attributes() != null) {
                payloadMap.putAll(event.attributes());
            }
            if (event.incidentReference() != null) {
                payloadMap.put("incidentReference", event.incidentReference());
            }
            if (event.environment() != null) {
                payloadMap.put("environment", event.environment());
            }

            Notification notification = new Notification(
                    UUID.randomUUID(),
                    event.projectId(),
                    member.userId(),
                    event.eventType(),
                    event.sourceEventId(),
                    event.resourceType(),
                    event.resourceId(),
                    event.incidentId(),
                    severity,
                    NotificationContentSanitizer.singleLine(event.title(), 255),
                    NotificationContentSanitizer.textBlock(event.summary(), 2000),
                    rendered.relativeActionUrl(),
                    payloadMap,
                    NotificationReadStatus.UNREAD,
                    null,
                    now
            );

            boolean inserted = repository.insertNotificationIgnoreConflict(notification);
            UUID notificationId = inserted ? notification.getId() : null;
            if (inserted) {
                metrics.recordNotificationCreated(event.eventType());
                // Notify SSE subscribers of unread inbox count refresh
                realtimeStreamPort.publishProjectEvent(event.projectId(), new RealtimeStreamEvent(
                        notification.getId().toString(),
                        "NOTIFICATION_CREATED",
                        event.projectId(),
                        event.incidentId(),
                        "NOTIFICATION",
                        notification.getId(),
                        severity.name(),
                        notification.getTitle(),
                        now,
                        Map.of("recipientUserId", member.userId().toString())
                ));
            }

            Set<NotificationChannel> channels = pref.getEnabledChannels();
            if (channels.contains(NotificationChannel.IN_APP) && inserted) {
                String key = event.sourceEventId() + ":IN_APP:" + member.userId();
                NotificationDelivery inAppDelivery = new NotificationDelivery(
                        UUID.randomUUID(), key, event.projectId(), notificationId, member.userId(), null,
                        event.eventType(), event.sourceEventId(), NotificationChannel.IN_APP,
                        "in-app://" + member.userId(), rendered.subject(), rendered.plainText(), null, null,
                        DeliveryStatus.SENT, 1, 1, now, null, null, null, null, null, now, now, now, 0L
                );
                if (repository.insertDeliveryIgnoreConflict(inAppDelivery)) {
                    deliveriesCreated++;
                    metrics.recordDeliverySent(NotificationChannel.IN_APP.name(), java.time.Duration.ZERO);
                }
            }

            if (channels.contains(NotificationChannel.EMAIL)
                    && config.isEmailEnabled()
                    && user.email() != null && !user.email().isBlank()) {
                String key = event.sourceEventId() + ":EMAIL:" + member.userId();
                String maskedEmail = maskEmail(user.email());
                if (pref.isSuppressedByQuietHours(NotificationChannel.EMAIL, severity, now)) {
                    NotificationDelivery suppressed = NotificationDelivery.createSuppressed(
                            key, event.projectId(), notificationId, member.userId(),
                            event.eventType(), event.sourceEventId(), NotificationChannel.EMAIL,
                            maskedEmail, rendered.subject(), "QUIET_HOURS_ACTIVE", now
                    );
                    if (repository.insertDeliveryIgnoreConflict(suppressed)) {
                        metrics.recordDeliverySuppressed(NotificationChannel.EMAIL.name());
                    }
                } else {
                    NotificationDelivery emailDelivery = NotificationDelivery.createPending(
                            key, event.projectId(), notificationId, member.userId(), null,
                            event.eventType(), event.sourceEventId(), NotificationChannel.EMAIL,
                            maskedEmail, rendered.subject(), rendered.plainText(), rendered.html(),
                            null, config.deliveryMaxAttempts(), now
                    );
                    if (repository.insertDeliveryIgnoreConflict(emailDelivery)) {
                        deliveriesCreated++;
                        metrics.recordDeliveryEnqueued(NotificationChannel.EMAIL.name());
                        eventPublisher.publishRequested(emailDelivery, 0L);
                    }
                }
            }
        }

        // Route configured project Slack/Webhook integrations
        List<ProjectNotificationIntegration> integrations = repository.findIntegrationsByProject(event.projectId());
        for (ProjectNotificationIntegration integration : integrations) {
            if (!integration.matches(event.eventType(), severity)) {
                continue;
            }
            if (integration.getChannelType() == NotificationChannel.SLACK && !config.isSlackEnabled()) {
                continue;
            }
            if (integration.getChannelType() == NotificationChannel.WEBHOOK && !config.isWebhookEnabled()) {
                continue;
            }
            String payloadJson = integration.getChannelType() == NotificationChannel.SLACK
                    ? rendered.slackPayloadJson()
                    : rendered.webhookPayloadJson();
            String key = event.sourceEventId() + ":" + integration.getChannelType().name() + ":" + integration.getId();
            NotificationDelivery delivery = NotificationDelivery.createPending(
                    key,
                    event.projectId(),
                    null,
                    null,
                    integration.getId(),
                    event.eventType(),
                    event.sourceEventId(),
                    integration.getChannelType(),
                    integration.getChannelType().name().toLowerCase() + ":" + integration.getName(),
                    rendered.subject(),
                    rendered.plainText(),
                    null,
                    payloadJson,
                    config.deliveryMaxAttempts(),
                    now
            );
            if (repository.insertDeliveryIgnoreConflict(delivery)) {
                deliveriesCreated++;
                metrics.recordDeliveryEnqueued(integration.getChannelType().name());
                eventPublisher.publishRequested(delivery, 0L);
            }
        }

        return deliveriesCreated;
    }

    private boolean isEligibleRecipient(NotificationTriggerEvent event, ProjectMemberSummary member) {
        if ("INCIDENT_ASSIGNED".equals(event.eventType())) {
            return member.userId().equals(event.assignedToUserId())
                    || member.role() == ProjectRole.OWNER
                    || member.role() == ProjectRole.MAINTAINER;
        }
        return true;
    }

    private NotificationPreference resolveEffectivePreference(UUID userId, UUID projectId, Instant now) {
        return repository.findPreference(userId, projectId)
                .or(() -> repository.findPreference(userId, null))
                .orElseGet(() -> NotificationPreference.defaultFor(userId, projectId, now));
    }

    private String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 1) {
            return "***" + (at >= 0 ? email.substring(at) : "");
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}
