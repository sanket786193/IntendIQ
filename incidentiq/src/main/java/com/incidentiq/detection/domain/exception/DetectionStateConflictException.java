package com.incidentiq.detection.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class DetectionStateConflictException extends DetectionException {
    public DetectionStateConflictException(String message, Throwable cause) {
        super(ErrorCode.CONFLICT, "DETECTION_STATE_CONFLICT", message, cause);
    }
}
