package com.incidentiq.detection.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class InvalidDetectionRuleException extends DetectionException {
    public InvalidDetectionRuleException(String message) {
        super(ErrorCode.VALIDATION_ERROR, "INVALID_DETECTION_RULE", message);
    }
}
