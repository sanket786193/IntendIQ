package com.incidentiq.analysis.application.port.out;

import com.incidentiq.analysis.domain.event.AnalysisLifecycleDomainEvent;

public interface AnalysisEventPublisherPort {

    void publishRequested(AnalysisLifecycleDomainEvent event);

    void publishCompleted(AnalysisLifecycleDomainEvent event);

    void publishFailed(AnalysisLifecycleDomainEvent event);
}
