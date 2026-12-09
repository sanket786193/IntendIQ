package com.incidentiq.incident.application.port.out;

import com.incidentiq.incident.domain.event.IncidentLifecycleDomainEvent;

public interface IncidentEventPublisherPort {

    void publishLifecycleEvent(IncidentLifecycleDomainEvent event);
}
