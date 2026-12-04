package com.incidentiq.detection.infrastructure.persistence.mapper;

import com.incidentiq.detection.application.port.out.ThresholdSnapshotCodecPort;
import com.incidentiq.detection.domain.model.ThresholdConfig;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

@Component
public class JacksonThresholdSnapshotCodec implements ThresholdSnapshotCodecPort {

    private final ObjectMapper objectMapper;

    public JacksonThresholdSnapshotCodec(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String serializeThresholdSnapshot(ThresholdConfig thresholdConfig) {
        return objectMapper.writeValueAsString(thresholdConfig);
    }
}
