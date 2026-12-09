package com.incidentiq.notification.application.usecase;

import com.incidentiq.notification.application.port.in.ExecuteNotificationDeliveryUseCase;
import com.incidentiq.notification.application.port.out.NotificationChannelSenderPort;
import com.incidentiq.notification.application.port.out.NotificationConfigPort;
import com.incidentiq.notification.application.port.out.NotificationEventPublisherPort;
import com.incidentiq.notification.application.port.out.NotificationMetricsPort;
import com.incidentiq.notification.application.port.out.NotificationRepositoryPort;
import com.incidentiq.notification.application.port.out.SecretCipherPort;
import com.incidentiq.notification.domain.exception.NotificationDeliveryException;
import com.incidentiq.notification.domain.model.DeliveryStatus;
import com.incidentiq.notification.domain.model.NotificationChannel;
import com.incidentiq.notification.domain.model.NotificationDelivery;
import com.incidentiq.notification.domain.model.NotificationDeliveryAttempt;
import com.incidentiq.notification.domain.model.ProjectNotificationIntegration;
import com.incidentiq.notification.domain.service.NotificationContentSanitizer;
import com.incidentiq.user.application.port.in.UserLookupPort;
import com.incidentiq.user.application.result.UserIdentityView;
import com.incidentiq.user.domain.model.UserId;
import com.incidentiq.user.domain.model.UserStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Worker execution engine claiming durable notification deliveries, dispatching via channel
 * adapters, applying exponential backoff or dead-lettering, and recovering crashed leases.
 */
@Service
public class NotificationDeliveryExecutionService implements ExecuteNotificationDeliveryUseCase {

    private static final Logger log = LoggerFactory.getLogger(NotificationDeliveryExecutionService.class);

    private final NotificationRepositoryPort repository;
    private final List<NotificationChannelSenderPort> channelSenders;
    private final UserLookupPort userLookupPort;
    private final SecretCipherPort secretCipher;
    private final NotificationEventPublisherPort eventPublisher;
    private final NotificationConfigPort config;
    private final NotificationMetricsPort metrics;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    public NotificationDeliveryExecutionService(
            NotificationRepositoryPort repository,
            List<NotificationChannelSenderPort> channelSenders,
            UserLookupPort userLookupPort,
            SecretCipherPort secretCipher,
            NotificationEventPublisherPort eventPublisher,
            NotificationConfigPort config,
            NotificationMetricsPort metrics,
            TransactionTemplate transactionTemplate,
            Clock clock
    ) {
        this.repository = repository;
        this.channelSenders = channelSenders;
        this.userLookupPort = userLookupPort;
        this.secretCipher = secretCipher;
        this.eventPublisher = eventPublisher;
        this.config = config;
        this.metrics = metrics;
        this.transactionTemplate = transactionTemplate;
        this.clock = clock;
    }

    @Override
    public int processPendingBatch(String workerId) {
        if (!config.isNotificationsEnabled()) {
            return 0;
        }
        Instant now = Instant.now(clock);
        UUID token = UUID.randomUUID();
        Instant leaseUntil = now.plus(config.deliveryLeaseDuration());
        List<NotificationDelivery> claimed = transactionTemplate.execute(tx ->
                repository.claimPendingBatch(workerId, token, now, leaseUntil, config.maxConcurrentDeliveryWorkers())
        );
        if (claimed == null || claimed.isEmpty()) {
            return 0;
        }
        for (NotificationDelivery delivery : claimed) {
            executeClaimed(delivery, workerId);
        }
        return claimed.size();
    }

    @Override
    public boolean executeDeliveryById(UUID deliveryId, String workerId) {
        if (!config.isNotificationsEnabled() || deliveryId == null) {
            return false;
        }
        Instant now = Instant.now(clock);
        UUID token = UUID.randomUUID();
        Instant leaseUntil = now.plus(config.deliveryLeaseDuration());
        NotificationDelivery claimed = transactionTemplate.execute(tx ->
                repository.claimSpecificDelivery(deliveryId, workerId, token, now, leaseUntil).orElse(null)
        );
        if (claimed == null) {
            return false;
        }
        executeClaimed(claimed, workerId);
        return true;
    }

    @Override
    public int recoverExpiredLeases() {
        Instant now = Instant.now(clock);
        Integer count = transactionTemplate.execute(tx ->
                repository.recoverExpiredLeases(now, now.plusSeconds(2), 50)
        );
        return count != null ? count : 0;
    }

    private void executeClaimed(NotificationDelivery delivery, String workerId) {
        UUID token = delivery.getClaimToken();
        long ver = delivery.getVersion();
        long startNanos = System.nanoTime();
        Instant attemptTime = Instant.now(clock);

        try {
            NotificationChannelSenderPort sender = channelSenders.stream()
                    .filter(s -> s.supports(delivery.getChannelType()))
                    .findFirst()
                    .orElseThrow(() -> new NotificationDeliveryException(
                            "CHANNEL_NOT_CONFIGURED",
                            "No sender registered for " + delivery.getChannelType(),
                            false
                    ));

            String destination = null;
            ProjectNotificationIntegration integration = null;

            if (delivery.getChannelType() == NotificationChannel.EMAIL) {
                UserIdentityView user = delivery.getRecipientUserId() != null
                        ? userLookupPort.findIdentityById(UserId.of(delivery.getRecipientUserId())).orElse(null)
                        : null;
                if (user == null || user.status() != UserStatus.ACTIVE || user.email() == null || user.email().isBlank()) {
                    throw new NotificationDeliveryException("RECIPIENT_UNAVAILABLE", "Recipient user inactive or missing email", false);
                }
                destination = user.email();
            } else if (delivery.getChannelType() == NotificationChannel.SLACK
                    || delivery.getChannelType() == NotificationChannel.WEBHOOK) {
                integration = delivery.getIntegrationId() != null
                        ? repository.findIntegrationById(delivery.getProjectId(), delivery.getIntegrationId()).orElse(null)
                        : null;
                if (integration == null || !integration.isEnabled()) {
                    throw new NotificationDeliveryException("INTEGRATION_DISABLED", "Integration disabled or removed", false);
                }
                destination = secretCipher.decrypt(integration.getTargetUrlCipher());
            }

            sender.send(delivery, destination, integration);

            Duration duration = Duration.ofNanos(System.nanoTime() - startNanos);
            Instant completedAt = Instant.now(clock);
            transactionTemplate.executeWithoutResult(tx -> {
                delivery.markSent(completedAt);
                if (repository.updateDeliveryWithLeaseCheck(delivery, token, ver)) {
                    repository.insertDeliveryAttempt(new NotificationDeliveryAttempt(
                            UUID.randomUUID(), delivery.getId(), delivery.getAttemptCount(), workerId,
                            "SENT", null, null, duration.toMillis(), completedAt
                    ));
                    eventPublisher.publishCompleted(delivery, delivery.getAttemptCount());
                }
            });
            metrics.recordDeliverySent(delivery.getChannelType().name(), duration);
        } catch (NotificationDeliveryException ex) {
            recordFailure(delivery, token, ver, workerId, ex.getFailureCode(), ex.getMessage(), ex.isRetryable(), startNanos, attemptTime);
        } catch (Exception ex) {
            recordFailure(delivery, token, ver, workerId, "UNEXPECTED_DELIVERY_ERROR", ex.getMessage(), true, startNanos, attemptTime);
        }
    }

    private void recordFailure(
            NotificationDelivery delivery,
            UUID token,
            long expectedVersion,
            String workerId,
            String code,
            String rawMessage,
            boolean retryable,
            long startNanos,
            Instant now
    ) {
        long durationMs = Duration.ofNanos(System.nanoTime() - startNanos).toMillis();
        String safeMsg = NotificationContentSanitizer.singleLine(rawMessage, 500);
        boolean willRetry = delivery.recordFailure(
                code, safeMsg, retryable, config.deliveryInitialBackoff(), config.deliveryMaxBackoff(), now
        );
        transactionTemplate.executeWithoutResult(tx -> {
            if (repository.updateDeliveryWithLeaseCheck(delivery, token, expectedVersion)) {
                repository.insertDeliveryAttempt(new NotificationDeliveryAttempt(
                        UUID.randomUUID(), delivery.getId(), delivery.getAttemptCount(), workerId,
                        willRetry ? "RETRY_SCHEDULED" : delivery.getStatus().name(), code, safeMsg, durationMs, now
                ));
                if (!willRetry) {
                    eventPublisher.publishFailed(delivery, delivery.getAttemptCount());
                }
            }
        });
        metrics.recordDeliveryFailed(delivery.getChannelType().name(), code);
        if (delivery.getStatus() == DeliveryStatus.DEAD_LETTER) {
            metrics.recordDeliveryDeadLetter(delivery.getChannelType().name());
        }
        log.warn("Notification deliveryId={} channel={} failed code={} retry={}",
                delivery.getId(), delivery.getChannelType(), code, willRetry);
    }
}
