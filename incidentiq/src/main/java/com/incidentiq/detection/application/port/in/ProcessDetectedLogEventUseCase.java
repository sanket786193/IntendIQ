package com.incidentiq.detection.application.port.in;

import com.incidentiq.detection.domain.model.DetectionEventInput;

public interface ProcessDetectedLogEventUseCase {

    ProcessingStatus process(DetectionEventInput event, String topic, int partition, long offset);

    enum ProcessingStatus {
        PROCESSED,
        DUPLICATE,
        LATE_EXCLUDED
    }
}
