package com.incidentiq.rag.application.port.out;

import com.incidentiq.rag.domain.event.RagLifecycleDomainEvent;

public interface RagEventPublisherPort {

    void publishIndexingRequested(RagLifecycleDomainEvent event);

    void publishIndexingCompleted(RagLifecycleDomainEvent event);

    void publishIndexingFailed(RagLifecycleDomainEvent event);

    void publishDocumentDeleted(RagLifecycleDomainEvent event);
}
