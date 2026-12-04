package com.incidentiq.service.application.port.out;

public interface ServiceEventPublisherPort {

    void publish(Object event);
}
