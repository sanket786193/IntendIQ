package com.incidentiq.detection.infrastructure.web.dto.response;

import com.incidentiq.detection.application.result.DetectionRuleResult;
import com.incidentiq.detection.domain.model.GroupingStrategy;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import com.incidentiq.detection.domain.model.RecoveryConfig;
import com.incidentiq.detection.domain.model.RuleCondition;
import com.incidentiq.detection.domain.model.RuleStatus;
import com.incidentiq.detection.domain.model.RuleType;
import com.incidentiq.detection.domain.model.ThresholdConfig;
import java.time.Instant;
import java.util.UUID;

public record DetectionRuleResponse(
        UUID id,
        UUID projectId,
        UUID serviceId,
        String serviceName,
        String name,
        String description,
        RuleType ruleType,
        RuleStatus status,
        String environment,
        RuleCondition conditions,
        GroupingStrategy groupingStrategy,
        ThresholdConfig thresholdConfig,
        int windowSeconds,
        int minimumSamples,
        IncidentSeverity severity,
        int cooldownSeconds,
        RecoveryConfig recoveryConfig,
        Instant suppressedUntil,
        int revision,
        UUID createdBy,
        Instant createdAt,
        Instant updatedAt
) {
    public static DetectionRuleResponse from(DetectionRuleResult r) {
        return new DetectionRuleResponse(
                r.id(), r.projectId(), r.serviceId(), r.serviceName(), r.name(), r.description(),
                r.ruleType(), r.status(), r.environment(), r.conditions(), r.groupingStrategy(),
                r.thresholdConfig(), r.windowSeconds(), r.minimumSamples(), r.severity(),
                r.cooldownSeconds(), r.recoveryConfig(), r.suppressedUntil(), r.revision(),
                r.createdBy(), r.createdAt(), r.updatedAt()
        );
    }
}
