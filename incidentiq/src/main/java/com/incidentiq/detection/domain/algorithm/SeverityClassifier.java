package com.incidentiq.detection.domain.algorithm;

import com.incidentiq.detection.domain.model.DetectionRule;
import com.incidentiq.detection.domain.model.IncidentSeverity;

/**
 * Deterministic incident severity classification honoring configured rule severity
 * and explicit multiplier escalation thresholds when configured.
 */
public class SeverityClassifier {

    public IncidentSeverity classify(DetectionRule rule, double observedValue, double thresholdValue) {
        Integer multiplier = rule.thresholdConfig().escalationMultiplier();
        if (multiplier != null && multiplier >= 2 && thresholdValue > 0 && observedValue >= thresholdValue * multiplier) {
            return rule.severity().escalateOneLevel();
        }
        return rule.severity();
    }
}
