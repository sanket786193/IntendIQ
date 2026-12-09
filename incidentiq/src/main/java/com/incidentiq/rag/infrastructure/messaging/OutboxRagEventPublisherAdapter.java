package com.incidentiq.rag.infrastructure.messaging;

import com.incidentiq.messaging.application.port.in.EnqueueOutboxEventUseCase;
import com.incidentiq.messaging.application.port.in.EnqueueOutboxEventUseCase.EnqueueKnowledgeDocumentDeletedCommand;
import com.incidentiq.messaging.application.port.in.EnqueueOutboxEventUseCase.EnqueueKnowledgeIndexingCompletedCommand;
import com.incidentiq.messaging.application.port.in.EnqueueOutboxEventUseCase.EnqueueKnowledgeIndexingFailedCommand;
import com.incidentiq.messaging.application.port.in.EnqueueOutboxEventUseCase.EnqueueKnowledgeIndexingRequestedCommand;
import com.incidentiq.rag.application.port.out.RagEventPublisherPort;
import com.incidentiq.rag.domain.event.RagLifecycleDomainEvent;
import org.springframework.stereotype.Component;

@Component
public class OutboxRagEventPublisherAdapter implements RagEventPublisherPort {

    private final EnqueueOutboxEventUseCase outboxUseCase;

    public OutboxRagEventPublisherAdapter(EnqueueOutboxEventUseCase outboxUseCase) {
        this.outboxUseCase = outboxUseCase;
    }

    @Override
    public void publishIndexingRequested(RagLifecycleDomainEvent e) {
        outboxUseCase.enqueueKnowledgeIndexingRequested(new EnqueueKnowledgeIndexingRequestedCommand(
                e.documentId(), e.documentVersionId(), e.indexingJobId(), e.projectId(), e.serviceId(),
                e.environment(), e.revision(), e.documentType(), e.sourceType(),
                e.correlationId(), e.causationId(), e.occurredAt()
        ));
    }

    @Override
    public void publishIndexingCompleted(RagLifecycleDomainEvent e) {
        outboxUseCase.enqueueKnowledgeIndexingCompleted(new EnqueueKnowledgeIndexingCompletedCommand(
                e.documentId(), e.documentVersionId(), e.indexingJobId(), e.projectId(), e.serviceId(),
                e.environment(), e.revision(), e.totalChunks(), e.embeddingModelKey(),
                e.correlationId(), e.causationId(), e.occurredAt()
        ));
    }

    @Override
    public void publishIndexingFailed(RagLifecycleDomainEvent e) {
        outboxUseCase.enqueueKnowledgeIndexingFailed(new EnqueueKnowledgeIndexingFailedCommand(
                e.documentId(), e.documentVersionId(), e.indexingJobId(), e.projectId(), e.serviceId(),
                e.environment(), e.revision(), e.failureCode(), e.correlationId(), e.causationId(), e.occurredAt()
        ));
    }

    @Override
    public void publishDocumentDeleted(RagLifecycleDomainEvent e) {
        outboxUseCase.enqueueKnowledgeDocumentDeleted(new EnqueueKnowledgeDocumentDeletedCommand(
                e.documentId(), e.projectId(), e.serviceId(), e.environment(), e.actorId(),
                e.reason(), e.version(), e.correlationId(), e.causationId(), e.occurredAt()
        ));
    }
}
