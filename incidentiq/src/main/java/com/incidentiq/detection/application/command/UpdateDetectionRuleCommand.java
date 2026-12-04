package com.incidentiq.detection.application.command;

import com.incidentiq.detection.domain.model.GroupingStrategy;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import com.incidentiq.detection.domain.model.RecoveryConfig;
import com.incidentiq.detection.domain.model.RuleCondition;
import com.incidentiq.detection.domain.model.ThresholdConfig;
import java.util.UUID;

public record UpdateDetectionRuleCommand(
        UUID projectId,
        UUID ruleId,
        UUID actingUserId,
        UUID serviceId,
        String name,
        String description,
        String environment,
        RuleCondition conditions,
        GroupingStrategy groupingStrategy,
        ThresholdConfig thresholdConfig,
        Integer windowSeconds,
        Integer minimumSamples,
        IncidentSeverity severity,
        Integer cooldownSeconds,
        RecoveryConfig recoveryConfig
) {
}
