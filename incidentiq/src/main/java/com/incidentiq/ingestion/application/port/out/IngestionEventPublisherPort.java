package com.incidentiq.ingestion.application.port.out;

import com.incidentiq.ingestion.domain.event.LogIngestedEvent;
import java.util.List;

public interface IngestionEventPublisherPort {

    void publish(LogIngestedEvent event);

    void publishBatch(List<LogIngestedEvent> events);
}
