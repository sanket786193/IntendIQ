package com.incidentiq.detection.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class DetectionProcessingException extends DetectionException {
    public DetectionProcessingException(String message, Throwable cause) {
        super(ErrorCode.INTERNAL_ERROR, "DETECTION_PROCESSING_FAILED", message, cause);
    }
}
