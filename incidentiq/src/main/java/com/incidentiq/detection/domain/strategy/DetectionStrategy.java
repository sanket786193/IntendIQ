package com.incidentiq.detection.domain.strategy;

import com.incidentiq.detection.domain.model.DetectionResult;
import com.incidentiq.detection.domain.model.DetectionRule;
import com.incidentiq.detection.domain.model.DetectionWindow;
import com.incidentiq.detection.domain.model.RuleType;
import java.time.Instant;

public interface DetectionStrategy {

    RuleType supportedType();

    DetectionResult evaluate(DetectionRule rule, DetectionWindow window, Instant evaluationTimestamp);
}
