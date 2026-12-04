package com.incidentiq.detection.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class InvalidDetectionWindowException extends DetectionException {
    public InvalidDetectionWindowException(String message) {
        super(ErrorCode.VALIDATION_ERROR, "INVALID_DETECTION_WINDOW", message);
    }
}
