package com.incidentiq.service.infrastructure.event;

import com.incidentiq.service.application.port.out.ServiceEventPublisherPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class SpringServiceEventPublisherAdapter implements ServiceEventPublisherPort {

    private final ApplicationEventPublisher applicationEventPublisher;

    public SpringServiceEventPublisherAdapter(ApplicationEventPublisher applicationEventPublisher) {
        this.applicationEventPublisher = applicationEventPublisher;
    }

    @Override
    public void publish(Object event) {
        applicationEventPublisher.publishEvent(event);
    }
}
