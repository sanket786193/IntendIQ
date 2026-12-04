package com.incidentiq.detection.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class InvalidDetectionThresholdException extends DetectionException {
    public InvalidDetectionThresholdException(String message) {
        super(ErrorCode.VALIDATION_ERROR, "INVALID_DETECTION_THRESHOLD", message);
    }
}
