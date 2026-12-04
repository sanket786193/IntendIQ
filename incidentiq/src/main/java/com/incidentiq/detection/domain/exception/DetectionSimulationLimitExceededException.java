package com.incidentiq.detection.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class DetectionSimulationLimitExceededException extends DetectionException {
    public DetectionSimulationLimitExceededException(String message) {
        super(ErrorCode.VALIDATION_ERROR, "DETECTION_SIMULATION_LIMIT_EXCEEDED", message);
    }
}
