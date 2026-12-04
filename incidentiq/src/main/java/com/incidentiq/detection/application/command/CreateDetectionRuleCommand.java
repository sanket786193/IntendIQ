package com.incidentiq.detection.application.command;

import com.incidentiq.detection.domain.model.GroupingStrategy;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import com.incidentiq.detection.domain.model.RecoveryConfig;
import com.incidentiq.detection.domain.model.RuleCondition;
import com.incidentiq.detection.domain.model.RuleType;
import com.incidentiq.detection.domain.model.ThresholdConfig;
import java.util.UUID;

public record CreateDetectionRuleCommand(
        UUID projectId,
        UUID actingUserId,
        UUID serviceId,
        String name,
        String description,
        RuleType ruleType,
        String environment,
        RuleCondition conditions,
        GroupingStrategy groupingStrategy,
        ThresholdConfig thresholdConfig,
        int windowSeconds,
        int minimumSamples,
        IncidentSeverity severity,
        int cooldownSeconds,
        RecoveryConfig recoveryConfig
) {
}
