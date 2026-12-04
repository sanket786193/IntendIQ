package com.incidentiq.detection.application.port.out;

import com.incidentiq.detection.domain.event.DetectionEpisodeCreated;

public interface DetectionEventPublisherPort {

    void publishIncidentDetected(DetectionEpisodeCreated event);
}
