package com.incidentiq.notification.infrastructure.messaging;

import com.incidentiq.messaging.application.port.in.EnqueueOutboxEventUseCase;
import com.incidentiq.messaging.application.port.in.EnqueueOutboxEventUseCase.EnqueueNotificationEventCommand;
import com.incidentiq.notification.application.port.out.NotificationEventPublisherPort;
import com.incidentiq.notification.domain.model.NotificationDelivery;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

@Component
public class OutboxNotificationEventPublisherAdapter implements NotificationEventPublisherPort {

    private final EnqueueOutboxEventUseCase outboxUseCase;
    private final Clock clock;

    public OutboxNotificationEventPublisherAdapter(EnqueueOutboxEventUseCase outboxUseCase, Clock clock) {
        this.outboxUseCase = outboxUseCase;
        this.clock = clock;
    }

    @Override
    public void publishRequested(NotificationDelivery delivery, long eventSequence) {
        enqueue("NOTIFICATION_REQUESTED", delivery, eventSequence);
    }

    @Override
    public void publishCompleted(NotificationDelivery delivery, long eventSequence) {
        enqueue("NOTIFICATION_COMPLETED", delivery, eventSequence);
    }

    @Override
    public void publishFailed(NotificationDelivery delivery, long eventSequence) {
        enqueue("NOTIFICATION_FAILED", delivery, eventSequence);
    }

    private void enqueue(String eventType, NotificationDelivery d, long seq) {
        outboxUseCase.enqueueNotificationEvent(new EnqueueNotificationEventCommand(
                eventType,
                d.getId(),
                d.getNotificationId(),
                d.getProjectId(),
                d.getChannelType().name(),
                d.getEventType(),
                d.getSourceEventId(),
                d.getStatus().name(),
                d.getLastErrorCode(),
                seq,
                MDC.get("correlationId"),
                d.getSourceEventId(),
                Instant.now(clock)
        ));
    }
}
