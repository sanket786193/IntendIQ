package com.incidentiq.detection.domain.exception;

import com.incidentiq.common.exception.ErrorCode;

public class DetectionCandidateNotFoundException extends DetectionException {
    public DetectionCandidateNotFoundException(String message) {
        super(ErrorCode.RESOURCE_NOT_FOUND, "DETECTION_CANDIDATE_NOT_FOUND", message);
    }
}
