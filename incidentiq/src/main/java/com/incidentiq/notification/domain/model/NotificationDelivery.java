package com.incidentiq.notification.domain.model;

import com.incidentiq.notification.domain.service.NotificationContentSanitizer;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class NotificationDelivery {

    private final UUID id;
    private final String idempotencyKey;
    private final UUID projectId;
    private final UUID notificationId;
    private final UUID recipientUserId;
    private final UUID integrationId;
    private final String eventType;
    private final UUID sourceEventId;
    private final NotificationChannel channelType;
    private final String destinationMasked;
    private final String subject;
    private final String bodyText;
    private final String bodyHtml;
    private final String payloadJson;
    private DeliveryStatus status;
    private int attemptCount;
    private final int maxAttempts;
    private Instant nextAttemptAt;
    private String claimedBy;
    private UUID claimToken;
    private Instant claimedUntil;
    private String lastErrorCode;
    private String lastErrorSummary;
    private Instant sentAt;
    private final Instant createdAt;
    private Instant updatedAt;
    private long version;

    public NotificationDelivery(
            UUID id,
            String idempotencyKey,
            UUID projectId,
            UUID notificationId,
            UUID recipientUserId,
            UUID integrationId,
            String eventType,
            UUID sourceEventId,
            NotificationChannel channelType,
            String destinationMasked,
            String subject,
            String bodyText,
            String bodyHtml,
            String payloadJson,
            DeliveryStatus status,
            int attemptCount,
            int maxAttempts,
            Instant nextAttemptAt,
            String claimedBy,
            UUID claimToken,
            Instant claimedUntil,
            String lastErrorCode,
            String lastErrorSummary,
            Instant sentAt,
            Instant createdAt,
            Instant updatedAt,
            long version
    ) {
        this.id = Objects.requireNonNull(id);
        this.idempotencyKey = Objects.requireNonNull(idempotencyKey);
        this.projectId = Objects.requireNonNull(projectId);
        this.notificationId = notificationId;
        this.recipientUserId = recipientUserId;
        this.integrationId = integrationId;
        this.eventType = Objects.requireNonNull(eventType);
        this.sourceEventId = Objects.requireNonNull(sourceEventId);
        this.channelType = Objects.requireNonNull(channelType);
        this.destinationMasked = Objects.requireNonNull(destinationMasked);
        this.subject = Objects.requireNonNull(subject);
        this.bodyText = Objects.requireNonNull(bodyText);
        this.bodyHtml = bodyHtml;
        this.payloadJson = payloadJson;
        this.status = Objects.requireNonNull(status);
        this.attemptCount = attemptCount;
        this.maxAttempts = maxAttempts;
        this.nextAttemptAt = Objects.requireNonNull(nextAttemptAt);
        this.claimedBy = claimedBy;
        this.claimToken = claimToken;
        this.claimedUntil = claimedUntil;
        this.lastErrorCode = lastErrorCode;
        this.lastErrorSummary = lastErrorSummary;
        this.sentAt = sentAt;
        this.createdAt = Objects.requireNonNull(createdAt);
        this.updatedAt = Objects.requireNonNull(updatedAt);
        this.version = version;
    }

    public static NotificationDelivery createPending(
            String idempotencyKey,
            UUID projectId,
            UUID notificationId,
            UUID recipientUserId,
            UUID integrationId,
            String eventType,
            UUID sourceEventId,
            NotificationChannel channelType,
            String destinationMasked,
            String subject,
            String bodyText,
            String bodyHtml,
            String payloadJson,
            int maxAttempts,
            Instant now
    ) {
        return new NotificationDelivery(
                UUID.randomUUID(),
                idempotencyKey,
                projectId,
                notificationId,
                recipientUserId,
                integrationId,
                eventType,
                sourceEventId,
                channelType,
                destinationMasked,
                NotificationContentSanitizer.singleLine(subject, 255),
                bodyText,
                bodyHtml,
                payloadJson,
                DeliveryStatus.PENDING,
                0,
                maxAttempts,
                now,
                null,
                null,
                null,
                null,
                null,
                null,
                now,
                now,
                0L
        );
    }

    public static NotificationDelivery createSuppressed(
            String idempotencyKey,
            UUID projectId,
            UUID notificationId,
            UUID recipientUserId,
            String eventType,
            UUID sourceEventId,
            NotificationChannel channelType,
            String destinationMasked,
            String subject,
            String reasonCode,
            Instant now
    ) {
        return new NotificationDelivery(
                UUID.randomUUID(),
                idempotencyKey,
                projectId,
                notificationId,
                recipientUserId,
                null,
                eventType,
                sourceEventId,
                channelType,
                destinationMasked,
                NotificationContentSanitizer.singleLine(subject, 255),
                "Suppressed by quiet hours",
                null,
                null,
                DeliveryStatus.SUPPRESSED,
                0,
                1,
                now,
                null,
                null,
                null,
                reasonCode,
                "Suppressed due to recipient quiet hours preference",
                null,
                now,
                now,
                0L
        );
    }

    public void claim(String workerId, UUID token, Instant leaseUntil, Instant now) {
        this.status = DeliveryStatus.PROCESSING;
        this.claimedBy = workerId;
        this.claimToken = token;
        this.claimedUntil = leaseUntil;
        this.updatedAt = now;
    }

    public void markSent(Instant now) {
        this.status = DeliveryStatus.SENT;
        this.attemptCount++;
        this.sentAt = now;
        this.claimedBy = null;
        this.claimToken = null;
        this.claimedUntil = null;
        this.lastErrorCode = null;
        this.lastErrorSummary = null;
        this.updatedAt = now;
    }

    public boolean recordFailure(
            String errorCode,
            String rawSummary,
            boolean retryable,
            Duration initialBackoff,
            Duration maxBackoff,
            Instant now
    ) {
        this.attemptCount++;
        this.lastErrorCode = NotificationContentSanitizer.singleLine(errorCode, 80);
        this.lastErrorSummary = NotificationContentSanitizer.singleLine(rawSummary, 500);
        this.claimedBy = null;
        this.claimToken = null;
        this.claimedUntil = null;
        this.updatedAt = now;

        if (retryable && this.attemptCount < this.maxAttempts) {
            this.status = DeliveryStatus.RETRY_SCHEDULED;
            long multiplier = 1L << Math.min(6, Math.max(0, this.attemptCount - 1));
            Duration delay = initialBackoff.multipliedBy(multiplier);
            if (delay.compareTo(maxBackoff) > 0) {
                delay = maxBackoff;
            }
            this.nextAttemptAt = now.plus(delay);
            return true;
        }
        this.status = this.attemptCount >= this.maxAttempts ? DeliveryStatus.DEAD_LETTER : DeliveryStatus.FAILED;
        return false;
    }

    public void requestManualRetry(Instant now) {
        if (this.status != DeliveryStatus.FAILED && this.status != DeliveryStatus.DEAD_LETTER) {
            throw new IllegalStateException("Only FAILED or DEAD_LETTER deliveries can be retried");
        }
        this.status = DeliveryStatus.RETRY_SCHEDULED;
        this.nextAttemptAt = now;
        this.claimedBy = null;
        this.claimToken = null;
        this.claimedUntil = null;
        this.updatedAt = now;
    }

    public UUID getId() { return id; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public UUID getProjectId() { return projectId; }
    public UUID getNotificationId() { return notificationId; }
    public UUID getRecipientUserId() { return recipientUserId; }
    public UUID getIntegrationId() { return integrationId; }
    public String getEventType() { return eventType; }
    public UUID getSourceEventId() { return sourceEventId; }
    public NotificationChannel getChannelType() { return channelType; }
    public String getDestinationMasked() { return destinationMasked; }
    public String getSubject() { return subject; }
    public String getBodyText() { return bodyText; }
    public String getBodyHtml() { return bodyHtml; }
    public String getPayloadJson() { return payloadJson; }
    public DeliveryStatus getStatus() { return status; }
    public int getAttemptCount() { return attemptCount; }
    public int getMaxAttempts() { return maxAttempts; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public String getClaimedBy() { return claimedBy; }
    public UUID getClaimToken() { return claimToken; }
    public Instant getClaimedUntil() { return claimedUntil; }
    public String getLastErrorCode() { return lastErrorCode; }
    public String getLastErrorSummary() { return lastErrorSummary; }
    public Instant getSentAt() { return sentAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
    public void incrementVersion() { this.version++; }
}
