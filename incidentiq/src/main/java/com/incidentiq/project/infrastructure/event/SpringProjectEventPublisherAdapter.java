package com.incidentiq.project.infrastructure.event;

import com.incidentiq.project.application.port.out.ProjectEventPublisherPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class SpringProjectEventPublisherAdapter implements ProjectEventPublisherPort {

    private final ApplicationEventPublisher applicationEventPublisher;

    public SpringProjectEventPublisherAdapter(ApplicationEventPublisher applicationEventPublisher) {
        this.applicationEventPublisher = applicationEventPublisher;
    }

    @Override
    public void publish(Object event) {
        applicationEventPublisher.publishEvent(event);
    }
}
