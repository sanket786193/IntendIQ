package com.incidentiq.detection.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class DetectionRuleNotFoundException extends DetectionException {
    public DetectionRuleNotFoundException(String message) {
        super(ErrorCode.RESOURCE_NOT_FOUND, "DETECTION_RULE_NOT_FOUND", message);
    }
}
