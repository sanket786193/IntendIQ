package com.incidentiq.project.application.port.out;

/**
 * Local in-process domain event publisher for the {@code project} module.
 */
public interface ProjectEventPublisherPort {

    void publish(Object event);
}
