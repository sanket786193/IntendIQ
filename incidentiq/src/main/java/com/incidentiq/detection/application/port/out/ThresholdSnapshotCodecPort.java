package com.incidentiq.detection.application.port.out;

import com.incidentiq.detection.domain.model.ThresholdConfig;

public interface ThresholdSnapshotCodecPort {

    String serializeThresholdSnapshot(ThresholdConfig thresholdConfig);
}
