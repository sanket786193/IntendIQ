package com.incidentiq.detection.infrastructure.web.dto.request;

import com.incidentiq.detection.domain.model.GroupingStrategy;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import com.incidentiq.detection.domain.model.RecoveryConfig;
import com.incidentiq.detection.domain.model.RuleCondition;
import com.incidentiq.detection.domain.model.RuleType;
import com.incidentiq.detection.domain.model.ThresholdConfig;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public record CreateDetectionRuleRequest(
        UUID serviceId,
        @NotBlank @Size(max = 150) String name,
        @Size(max = 1000) String description,
        @NotNull String type,
        String environment,
        ConditionsDto conditions,
        String groupBy,
        @Min(1) Integer windowSeconds,
        Integer threshold,
        Double thresholdPercent,
        Long latencyThresholdMs,
        Integer minimumViolations,
        @Min(1) Integer minimumSamples,
        Integer escalationMultiplier,
        @NotBlank String severity,
        @Min(0) Integer cooldownSeconds,
        RecoveryDto recovery
) {
    public RuleType toRuleType() {
        return RuleType.fromString(type);
    }

    public GroupingStrategy toGroupingStrategy() {
        return GroupingStrategy.fromString(groupBy);
    }

    public IncidentSeverity toSeverity() {
        return IncidentSeverity.fromString(severity);
    }

    public RuleCondition toRuleCondition() {
        if (conditions == null) {
            return RuleCondition.empty();
        }
        return new RuleCondition(
                conditions.levels(),
                conditions.exceptionTypes(),
                conditions.criticalExceptions(),
                conditions.messageContains(),
                conditions.eventCategory(),
                conditions.failureHttpStatuses()
        );
    }

    public ThresholdConfig toThresholdConfig() {
        RuleType rt = toRuleType();
        Integer effCount = threshold != null ? threshold : (rt == RuleType.CRITICAL_EVENT ? 1 : null);
        return new ThresholdConfig(effCount, thresholdPercent, latencyThresholdMs, minimumViolations, escalationMultiplier);
    }

    public RecoveryConfig toRecoveryConfig(RuleType rt, ThresholdConfig tc) {
        if (recovery == null) {
            return RecoveryConfig.defaultFor(rt, tc);
        }
        return new RecoveryConfig(
                recovery.recoveryThreshold() != null ? recovery.recoveryThreshold() : 0.0,
                recovery.recoveryDurationSeconds() != null ? recovery.recoveryDurationSeconds() : 60,
                recovery.minimumRecoverySamples() != null ? recovery.minimumRecoverySamples() : 1
        );
    }

    public record ConditionsDto(
            Set<String> levels,
            Set<String> exceptionTypes,
            Set<String> criticalExceptions,
            List<String> messageContains,
            String eventCategory,
            Set<Integer> failureHttpStatuses
    ) {
    }

    public record RecoveryDto(
            Double recoveryThreshold,
            Integer recoveryDurationSeconds,
            Integer minimumRecoverySamples
    ) {
    }
}
