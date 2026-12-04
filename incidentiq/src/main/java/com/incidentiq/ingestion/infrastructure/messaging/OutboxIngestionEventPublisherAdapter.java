package com.incidentiq.ingestion.infrastructure.messaging;

import com.incidentiq.ingestion.application.port.out.IngestionEventPublisherPort;
import com.incidentiq.ingestion.domain.event.LogIngestedEvent;
import com.incidentiq.messaging.application.port.in.EnqueueOutboxEventUseCase;
import com.incidentiq.messaging.application.port.in.EnqueueOutboxEventUseCase.EnqueueLogIngestedCommand;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Adapter translating {@code ingestion} domain events onto the public
 * {@link EnqueueOutboxEventUseCase} boundary of the {@code messaging} module
 * inside the active database transaction.
 */
@Component
public class OutboxIngestionEventPublisherAdapter implements IngestionEventPublisherPort {

    private final EnqueueOutboxEventUseCase enqueueOutboxEventUseCase;

    public OutboxIngestionEventPublisherAdapter(EnqueueOutboxEventUseCase enqueueOutboxEventUseCase) {
        this.enqueueOutboxEventUseCase = enqueueOutboxEventUseCase;
    }

    @Override
    public void publish(LogIngestedEvent event) {
        if (event == null) {
            return;
        }
        enqueueOutboxEventUseCase.enqueue(toCommand(event));
    }

    @Override
    public void publishBatch(List<LogIngestedEvent> events) {
        if (events == null || events.isEmpty()) {
            return;
        }
        List<EnqueueLogIngestedCommand> commands = events.stream()
                .map(this::toCommand)
                .toList();
        enqueueOutboxEventUseCase.enqueueLogIngestedBatch(commands);
    }

    private EnqueueLogIngestedCommand toCommand(LogIngestedEvent event) {
        return new EnqueueLogIngestedCommand(
                event.logId(),
                event.sourceEventId(),
                event.projectId(),
                event.serviceId(),
                event.environment(),
                event.level(),
                event.message(),
                event.exceptionType(),
                event.loggerName(),
                event.topStackFrame(),
                event.eventCategory(),
                event.requestId(),
                event.httpStatus(),
                event.durationMs(),
                event.traceId(),
                event.correlationId(),
                event.occurredAt()
        );
    }
}
