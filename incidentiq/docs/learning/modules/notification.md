# notification

[Contents](../README.md) · [Database](../08-postgresql-mastery.md) · [Tests](../21-testing-mastery.md)

Route lifecycle input to recipient and channel work. A delivery worker attempts the external effect. In-app records and SSE give users a read path.

NotificationRoutingService inserts notifications and deliveries with conflict handling under a transaction. Routing can publish realtime signals. A push is not proof of commit. Delivery fan-out grows with recipients times channels. Validate webhook destinations and avoid sending the same external effect twice on timeout.

## Walk the boundary



[NotificationRoutingService](../../../src/main/java/com/incidentiq/notification/application/usecase/NotificationRoutingService.java)

```java
public NotificationRoutingService(
@Transactional
public int processTriggerEvent(NotificationTriggerEvent event) {
realtimeStreamPort.publishProjectEvent(event.projectId(), new RealtimeStreamEvent(
members.stream().map(ProjectMemberSummary::userId).toList()
realtimeStreamPort.publishProjectEvent(event.projectId(), new RealtimeStreamEvent(
eventPublisher.publishRequested(emailDelivery, 0L);
eventPublisher.publishRequested(delivery, 0L);
```



[NotificationDeliveryExecutionService](../../../src/main/java/com/incidentiq/notification/application/usecase/NotificationDeliveryExecutionService.java)

```java
public NotificationDeliveryExecutionService(
public int processPendingBatch(String workerId) {
List<NotificationDelivery> claimed = transactionTemplate.execute(tx ->
repository.claimPendingBatch(workerId, token, now, leaseUntil, config.maxConcurrentDeliveryWorkers())
public boolean executeDeliveryById(UUID deliveryId, String workerId) {
NotificationDelivery claimed = transactionTemplate.execute(tx ->
repository.claimSpecificDelivery(deliveryId, workerId, token, now, leaseUntil).orElse(null)
public int recoverExpiredLeases() {
Integer count = transactionTemplate.execute(tx ->
throw new NotificationDeliveryException("RECIPIENT_UNAVAILABLE", "Recipient user inactive or missing email", false);
throw new NotificationDeliveryException("INTEGRATION_DISABLED", "Integration disabled or removed", false);
eventPublisher.publishCompleted(delivery, delivery.getAttemptCount());
eventPublisher.publishFailed(delivery, delivery.getAttemptCount());
```

These are selected lines in file order. Match annotations to the full signature before inferring transaction scope. A call through a Spring proxy can start or join a transaction. A local call alone cannot establish that guarantee.

Direct project imports — common, user, audit, project, reliability, messaging. Key tables touched or relied on — notifications, notification_deliveries, notification_delivery_attempts. See the schema chapter for exact constraints and additional dependencies.

## HTTP and authorization

[NotificationController](../../../src/main/java/com/incidentiq/notification/infrastructure/web/NotificationController.java)

```java
@GetMapping("/api/v1/notifications")
@GetMapping("/api/v1/notifications/unread-count")
@PostMapping("/api/v1/notifications/{notificationId}/read")
@PostMapping("/api/v1/notifications/read-all")
@GetMapping("/api/v1/users/me/notification-preferences")
@PutMapping("/api/v1/users/me/notification-preferences")
```

[ProjectEventsStreamController](../../../src/main/java/com/incidentiq/notification/infrastructure/web/ProjectEventsStreamController.java)

```java
@RequestMapping("/api/v1/projects/{projectId}/events")
@GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
```

[ProjectNotificationController](../../../src/main/java/com/incidentiq/notification/infrastructure/web/ProjectNotificationController.java)

```java
@RequestMapping("/api/v1/projects/{projectId}")
@GetMapping("/notification-preferences")
@PutMapping("/notification-preferences")
@GetMapping("/notifications/integrations")
@PostMapping("/notifications/integrations")
@PatchMapping("/notifications/integrations/{integrationId}")
@DeleteMapping("/notifications/integrations/{integrationId}")
@GetMapping("/notifications/deliveries")
@GetMapping("/notifications/deliveries/{deliveryId}")
@PostMapping("/notifications/deliveries/{deliveryId}/retry")
```

## Design review

Route lifecycle input to recipient and channel work. What breaks if you collapse the boundary between NotificationRoutingService and NotificationDeliveryExecutionService? Use the dependency list to identify which test doubles or integrations would change.

**Failure drill** — A remote endpoint accepts and times out. Provide downstream deduplication and reconcile attempts. Count external calls separately from local loops. Estimate the effect of doubling the input using the [algorithm guide](../11-algorithms-and-dsa.md).

**Test reading** — [NotificationAndDashboardWebSecuritySliceTest](../../../src/test/java/com/incidentiq/notification/NotificationAndDashboardWebSecuritySliceTest.java), [NotificationDashboardSsePostgresKafkaIntegrationTest](../../../src/test/java/com/incidentiq/notification/NotificationDashboardSsePostgresKafkaIntegrationTest.java), [NotificationDomainAndRoutingTest](../../../src/test/java/com/incidentiq/notification/NotificationDomainAndRoutingTest.java). Check assertions before claiming coverage of this drill.

## Package map and public operations

- [ExecuteNotificationDeliveryUseCase](../../../src/main/java/com/incidentiq/notification/application/port/in/ExecuteNotificationDeliveryUseCase.java) · application.port.in.ExecuteNotificationDeliveryUseCase — interface ExecuteNotificationDeliveryUseCase
- [ManageNotificationsUseCase](../../../src/main/java/com/incidentiq/notification/application/port/in/ManageNotificationsUseCase.java) · application.port.in.ManageNotificationsUseCase — interface ManageNotificationsUseCase
- [ProcessNotificationEventUseCase](../../../src/main/java/com/incidentiq/notification/application/port/in/ProcessNotificationEventUseCase.java) · application.port.in.ProcessNotificationEventUseCase — interface ProcessNotificationEventUseCase
- [RealtimeEventStreamUseCase](../../../src/main/java/com/incidentiq/notification/application/port/in/RealtimeEventStreamUseCase.java) · application.port.in.RealtimeEventStreamUseCase — interface RealtimeEventStreamUseCase
- [NotificationChannelSenderPort](../../../src/main/java/com/incidentiq/notification/application/port/out/NotificationChannelSenderPort.java) · application.port.out.NotificationChannelSenderPort — interface NotificationChannelSenderPort
- [NotificationConfigPort](../../../src/main/java/com/incidentiq/notification/application/port/out/NotificationConfigPort.java) · application.port.out.NotificationConfigPort — interface NotificationConfigPort
- [NotificationEventPublisherPort](../../../src/main/java/com/incidentiq/notification/application/port/out/NotificationEventPublisherPort.java) · application.port.out.NotificationEventPublisherPort — interface NotificationEventPublisherPort
- [NotificationMetricsPort](../../../src/main/java/com/incidentiq/notification/application/port/out/NotificationMetricsPort.java) · application.port.out.NotificationMetricsPort — interface NotificationMetricsPort
- [NotificationRepositoryPort](../../../src/main/java/com/incidentiq/notification/application/port/out/NotificationRepositoryPort.java) · application.port.out.NotificationRepositoryPort — interface NotificationRepositoryPort
- [RealtimeStreamPort](../../../src/main/java/com/incidentiq/notification/application/port/out/RealtimeStreamPort.java) · application.port.out.RealtimeStreamPort — interface RealtimeStreamPort
- [SecretCipherPort](../../../src/main/java/com/incidentiq/notification/application/port/out/SecretCipherPort.java) · application.port.out.SecretCipherPort — interface SecretCipherPort
- [NotificationTemplateService](../../../src/main/java/com/incidentiq/notification/application/template/NotificationTemplateService.java) · application.template.NotificationTemplateService — render, RenderedTemplates
- [NotificationDeliveryExecutionService](../../../src/main/java/com/incidentiq/notification/application/usecase/NotificationDeliveryExecutionService.java) · application.usecase.NotificationDeliveryExecutionService — processPendingBatch, executeDeliveryById, recoverExpiredLeases
- [NotificationManagementService](../../../src/main/java/com/incidentiq/notification/application/usecase/NotificationManagementService.java) · application.usecase.NotificationManagementService — listUserNotifications, countUnreadNotifications, markNotificationRead, markAllNotificationsRead, getPreference, updatePreference, listIntegrations, createIntegration, updateIntegration, deleteIntegration
- [NotificationRoutingService](../../../src/main/java/com/incidentiq/notification/application/usecase/NotificationRoutingService.java) · application.usecase.NotificationRoutingService — processTriggerEvent
- [NotificationConflictException](../../../src/main/java/com/incidentiq/notification/domain/exception/NotificationConflictException.java) · domain.exception.NotificationConflictException — class NotificationConflictException
- [NotificationDeliveryException](../../../src/main/java/com/incidentiq/notification/domain/exception/NotificationDeliveryException.java) · domain.exception.NotificationDeliveryException — getFailureCode, isRetryable
- [NotificationException](../../../src/main/java/com/incidentiq/notification/domain/exception/NotificationException.java) · domain.exception.NotificationException — class NotificationException
- [NotificationNotFoundException](../../../src/main/java/com/incidentiq/notification/domain/exception/NotificationNotFoundException.java) · domain.exception.NotificationNotFoundException — class NotificationNotFoundException
- [NotificationValidationException](../../../src/main/java/com/incidentiq/notification/domain/exception/NotificationValidationException.java) · domain.exception.NotificationValidationException — class NotificationValidationException
- [DeliveryStatus](../../../src/main/java/com/incidentiq/notification/domain/model/DeliveryStatus.java) · domain.model.DeliveryStatus — isTerminal
- [Notification](../../../src/main/java/com/incidentiq/notification/domain/model/Notification.java) · domain.model.Notification — markRead, getId, getProjectId, getRecipientUserId, getEventType, getSourceEventId, getResourceType, getResourceId, getIncidentId, getSeverity
- [NotificationChannel](../../../src/main/java/com/incidentiq/notification/domain/model/NotificationChannel.java) · domain.model.NotificationChannel — fromString
- [NotificationDelivery](../../../src/main/java/com/incidentiq/notification/domain/model/NotificationDelivery.java) · domain.model.NotificationDelivery — createPending, createSuppressed, claim, markSent, recordFailure, requestManualRetry, getId, getIdempotencyKey, getProjectId, getNotificationId
- [NotificationDeliveryAttempt](../../../src/main/java/com/incidentiq/notification/domain/model/NotificationDeliveryAttempt.java) · domain.model.NotificationDeliveryAttempt — record NotificationDeliveryAttempt
- [NotificationPreference](../../../src/main/java/com/incidentiq/notification/domain/model/NotificationPreference.java) · domain.model.NotificationPreference — defaultFor, shouldReceiveEvent, isSuppressedByQuietHours, update, getId, getUserId, getProjectId, getEnabledChannels, getSubscribedEventTypes, getMinimumSeverity
- [NotificationReadStatus](../../../src/main/java/com/incidentiq/notification/domain/model/NotificationReadStatus.java) · domain.model.NotificationReadStatus — enum NotificationReadStatus
- [NotificationSeverity](../../../src/main/java/com/incidentiq/notification/domain/model/NotificationSeverity.java) · domain.model.NotificationSeverity — rank, meetsMinimum, fromString
- [NotificationTriggerEvent](../../../src/main/java/com/incidentiq/notification/domain/model/NotificationTriggerEvent.java) · domain.model.NotificationTriggerEvent — record NotificationTriggerEvent
- [ProjectNotificationIntegration](../../../src/main/java/com/incidentiq/notification/domain/model/ProjectNotificationIntegration.java) · domain.model.ProjectNotificationIntegration — matches, update, getId, getProjectId, getChannelType, getName, getTargetUrlCipher, getSigningSecretCipher, getSubscribedEventTypes, getMinimumSeverity
- [HmacSignatureSigner](../../../src/main/java/com/incidentiq/notification/domain/service/HmacSignatureSigner.java) · domain.service.HmacSignatureSigner — sign
- [NotificationContentSanitizer](../../../src/main/java/com/incidentiq/notification/domain/service/NotificationContentSanitizer.java) · domain.service.NotificationContentSanitizer — singleLine, textBlock, redactSecrets, escapeHtml, sanitizeRelativeActionUrl, maskUrlForDisplay
- [QuietHoursEvaluator](../../../src/main/java/com/incidentiq/notification/domain/service/QuietHoursEvaluator.java) · domain.service.QuietHoursEvaluator — validateConfiguration, parseTime, isWithinQuietHours
- [WebhookUrlValidator](../../../src/main/java/com/incidentiq/notification/domain/service/WebhookUrlValidator.java) · domain.service.WebhookUrlValidator — validateAndParse, isDisallowedAddress
- [EmailNotificationChannelAdapter](../../../src/main/java/com/incidentiq/notification/infrastructure/channel/EmailNotificationChannelAdapter.java) · infrastructure.channel.EmailNotificationChannelAdapter — setCircuitBreakerPort, supports, send, deliverOverStreams
- [InAppNotificationChannelAdapter](../../../src/main/java/com/incidentiq/notification/infrastructure/channel/InAppNotificationChannelAdapter.java) · infrastructure.channel.InAppNotificationChannelAdapter — supports, send
- [SlackNotificationChannelAdapter](../../../src/main/java/com/incidentiq/notification/infrastructure/channel/SlackNotificationChannelAdapter.java) · infrastructure.channel.SlackNotificationChannelAdapter — setCircuitBreakerPort, supports, send
- [WebhookNotificationChannelAdapter](../../../src/main/java/com/incidentiq/notification/infrastructure/channel/WebhookNotificationChannelAdapter.java) · infrastructure.channel.WebhookNotificationChannelAdapter — setCircuitBreakerPort, supports, send
- [NotificationConfigAdapter](../../../src/main/java/com/incidentiq/notification/infrastructure/config/NotificationConfigAdapter.java) · infrastructure.config.NotificationConfigAdapter — class NotificationConfigAdapter
- [NotificationExecutorConfig](../../../src/main/java/com/incidentiq/notification/infrastructure/config/NotificationExecutorConfig.java) · infrastructure.config.NotificationExecutorConfig — notificationDeliveryWorkerExecutor
- [NotificationProperties](../../../src/main/java/com/incidentiq/notification/infrastructure/config/NotificationProperties.java) · infrastructure.config.NotificationProperties — isEnabled, setEnabled, getAppBaseUrl, setAppBaseUrl, getConsumer, getEmail, getSlack, getWebhook, getDelivery, getGroupId
- [BoundedNotificationDeliveryScheduler](../../../src/main/java/com/incidentiq/notification/infrastructure/kafka/BoundedNotificationDeliveryScheduler.java) · infrastructure.kafka.BoundedNotificationDeliveryScheduler — pollDeliveries, recoverExpiredLeases
- [KafkaNotificationConsumer](../../../src/main/java/com/incidentiq/notification/infrastructure/kafka/KafkaNotificationConsumer.java) · infrastructure.kafka.KafkaNotificationConsumer — onMessage
- [NotificationKafkaConfig](../../../src/main/java/com/incidentiq/notification/infrastructure/kafka/NotificationKafkaConfig.java) · infrastructure.kafka.NotificationKafkaConfig — notificationKafkaListenerContainerFactory
- [OutboxNotificationEventPublisherAdapter](../../../src/main/java/com/incidentiq/notification/infrastructure/messaging/OutboxNotificationEventPublisherAdapter.java) · infrastructure.messaging.OutboxNotificationEventPublisherAdapter — publishRequested, publishCompleted, publishFailed
- [MicrometerNotificationMetricsAdapter](../../../src/main/java/com/incidentiq/notification/infrastructure/metrics/MicrometerNotificationMetricsAdapter.java) · infrastructure.metrics.MicrometerNotificationMetricsAdapter — recordNotificationCreated, recordDeliveryEnqueued, recordDeliverySuppressed, recordDeliverySent, recordDeliveryFailed, recordDeliveryDeadLetter
- [JdbcNotificationRepositoryAdapter](../../../src/main/java/com/incidentiq/notification/infrastructure/persistence/JdbcNotificationRepositoryAdapter.java) · infrastructure.persistence.JdbcNotificationRepositoryAdapter — insertNotificationIgnoreConflict, findUserNotifications, countUserNotifications, countUnreadNotifications, findNotificationByIdForUser, markNotificationRead, markAllNotificationsRead, findPreference, upsertPreference, saveIntegration
- [AesSecretCipherAdapter](../../../src/main/java/com/incidentiq/notification/infrastructure/security/AesSecretCipherAdapter.java) · infrastructure.security.AesSecretCipherAdapter — encrypt, decrypt
- [SseNotificationBrokerAdapter](../../../src/main/java/com/incidentiq/notification/infrastructure/sse/SseNotificationBrokerAdapter.java) · infrastructure.sse.SseNotificationBrokerAdapter — configureShutdownHook, configureCrossInstanceBus, subscribe, openEmitter, publishProjectEvent, closeAllConnections, sendHeartbeatsAndRevalidateMemberships, activeConnectionCount
- [SseProperties](../../../src/main/java/com/incidentiq/notification/infrastructure/sse/SseProperties.java) · infrastructure.sse.SseProperties — isEnabled, setEnabled, getEmitterTimeout, setEmitterTimeout, getHeartbeatInterval, setHeartbeatInterval, getMaxConnectionsPerUser, setMaxConnectionsPerUser, getMaxConnectionsPerProject, setMaxConnectionsPerProject
- [NotificationController](../../../src/main/java/com/incidentiq/notification/infrastructure/web/NotificationController.java) · infrastructure.web.NotificationController — listMyNotifications, unreadCount, markRead, markAllRead, getGlobalPreferences, updateGlobalPreferences
- [ProjectEventsStreamController](../../../src/main/java/com/incidentiq/notification/infrastructure/web/ProjectEventsStreamController.java) · infrastructure.web.ProjectEventsStreamController — streamProjectEvents
- [ProjectNotificationController](../../../src/main/java/com/incidentiq/notification/infrastructure/web/ProjectNotificationController.java) · infrastructure.web.ProjectNotificationController — getProjectPreference, updateProjectPreference, listIntegrations, createIntegration, updateIntegration, deleteIntegration, listDeliveries, getDeliveryDetails, retryDelivery
- [NotificationDtos](../../../src/main/java/com/incidentiq/notification/infrastructure/web/dto/NotificationDtos.java) · infrastructure.web.dto.NotificationDtos — NotificationResponse, from, UnreadCountResponse, UpdatePreferenceRequest, PreferenceResponse, CreateIntegrationRequest, UpdateIntegrationRequest, IntegrationResponse, DeliveryResponse, DeliveryDetailsResponse
