package com.incidentiq.detection.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class DetectionRuleLimitExceededException extends DetectionException {
    public DetectionRuleLimitExceededException(String message) {
        super(ErrorCode.CONFLICT, "DETECTION_RULE_LIMIT_EXCEEDED", message);
    }
}
