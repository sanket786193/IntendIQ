package com.incidentiq.detection.domain.model;

import com.incidentiq.detection.domain.exception.InvalidDetectionRuleException;
import com.incidentiq.detection.domain.exception.InvalidDetectionThresholdException;
import com.incidentiq.detection.domain.exception.InvalidDetectionWindowException;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Configurable rule aggregate defining when a project or service's ingested logs
 * constitute a detection episode.
 */
public record DetectionRule(
        UUID id,
        UUID projectId,
        UUID serviceId,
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
        Instant updatedAt,
        long version
) {
    private static final Set<String> VALID_ENVIRONMENTS = Set.of("DEVELOPMENT", "STAGING", "PRODUCTION");

    public DetectionRule {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(projectId, "projectId must not be null");
        if (name == null || name.isBlank() || name.trim().length() > 150) {
            throw new InvalidDetectionRuleException("Rule name must be 1..150 characters");
        }
        name = name.trim();
        description = description != null ? description.trim() : null;
        Objects.requireNonNull(ruleType, "ruleType must not be null");
        Objects.requireNonNull(status, "status must not be null");
        if (environment != null && !environment.isBlank()) {
            environment = environment.trim().toUpperCase(Locale.ROOT);
            if (!VALID_ENVIRONMENTS.contains(environment)) {
                throw new InvalidDetectionRuleException("Unsupported environment filter: " + environment);
            }
        } else {
            environment = null;
        }
        conditions = conditions == null ? RuleCondition.empty() : conditions;
        groupingStrategy = groupingStrategy == null ? GroupingStrategy.ERROR_FINGERPRINT : groupingStrategy;
        Objects.requireNonNull(thresholdConfig, "thresholdConfig must not be null");
        if (windowSeconds < 1) {
            throw new InvalidDetectionWindowException("windowSeconds must be >= 1");
        }
        if (minimumSamples < 1) {
            throw new InvalidDetectionThresholdException("minimumSamples must be >= 1");
        }
        Objects.requireNonNull(severity, "severity must not be null");
        if (cooldownSeconds < 0) {
            throw new InvalidDetectionRuleException("cooldownSeconds must be >= 0");
        }
        recoveryConfig = recoveryConfig == null ? RecoveryConfig.defaultFor(ruleType, thresholdConfig) : recoveryConfig;
        if (revision < 1) {
            throw new InvalidDetectionRuleException("revision must be >= 1");
        }
        Objects.requireNonNull(createdBy, "createdBy must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        Objects.requireNonNull(updatedAt, "updatedAt must not be null");

        validateRuleTypeInvariants(ruleType, thresholdConfig, minimumSamples);
    }

    private static void validateRuleTypeInvariants(
            RuleType type,
            ThresholdConfig threshold,
            int minimumSamples
    ) {
        switch (type) {
            case ERROR_COUNT -> {
                if (threshold.countThreshold() == null || threshold.countThreshold() < 1) {
                    throw new InvalidDetectionThresholdException("ERROR_COUNT requires countThreshold >= 1");
                }
            }
            case ERROR_RATE -> {
                Double pct = threshold.percentageThreshold();
                if (pct == null || Double.isNaN(pct) || Double.isInfinite(pct) || pct <= 0.0 || pct > 100.0) {
                    throw new InvalidDetectionThresholdException("ERROR_RATE requires percentageThreshold in (0, 100]");
                }
                if (minimumSamples < 1) {
                    throw new InvalidDetectionThresholdException("ERROR_RATE requires minimumSamples >= 1");
                }
            }
            case LATENCY_THRESHOLD -> {
                if (threshold.latencyThresholdMs() == null || threshold.latencyThresholdMs() < 1L) {
                    throw new InvalidDetectionThresholdException("LATENCY_THRESHOLD requires latencyThresholdMs >= 1");
                }
                if (threshold.minimumViolations() == null || threshold.minimumViolations() < 1) {
                    throw new InvalidDetectionThresholdException("LATENCY_THRESHOLD requires minimumViolations >= 1");
                }
            }
            case CRITICAL_EVENT -> {
                // Single qualifying critical event can trigger
            }
        }
    }

    public boolean isApplicableTo(DetectionEventInput event) {
        if (status != RuleStatus.ACTIVE) {
            return false;
        }
        if (!projectId.equals(event.projectId())) {
            return false;
        }
        if (serviceId != null && !serviceId.equals(event.serviceId())) {
            return false;
        }
        if (environment != null && !environment.equalsIgnoreCase(event.environment())) {
            return false;
        }
        return true;
    }

    public boolean isSuppressedAt(Instant now) {
        return suppressedUntil != null && now.isBefore(suppressedUntil);
    }

    public double primaryThresholdValue() {
        return switch (ruleType) {
            case ERROR_COUNT -> thresholdConfig.countThreshold() != null ? thresholdConfig.countThreshold() : 1.0;
            case ERROR_RATE -> thresholdConfig.percentageThreshold() != null ? thresholdConfig.percentageThreshold() : 10.0;
            case LATENCY_THRESHOLD -> thresholdConfig.minimumViolations() != null ? thresholdConfig.minimumViolations() : 1.0;
            case CRITICAL_EVENT -> 1.0;
        };
    }

    public DetectionRule withRevisionUpdate(
            UUID newServiceId,
            String newName,
            String newDescription,
            String newEnvironment,
            RuleCondition newConditions,
            GroupingStrategy newGrouping,
            ThresholdConfig newThreshold,
            int newWindowSeconds,
            int newMinimumSamples,
            IncidentSeverity newSeverity,
            int newCooldownSeconds,
            RecoveryConfig newRecoveryConfig,
            Instant now
    ) {
        if (status == RuleStatus.ARCHIVED) {
            throw new InvalidDetectionRuleException("Archived detection rules cannot be modified");
        }
        return new DetectionRule(
                id,
                projectId,
                newServiceId,
                newName != null ? newName : name,
                newDescription != null ? newDescription : description,
                ruleType,
                status,
                newEnvironment,
                newConditions != null ? newConditions : conditions,
                newGrouping != null ? newGrouping : groupingStrategy,
                newThreshold != null ? newThreshold : thresholdConfig,
                newWindowSeconds,
                newMinimumSamples,
                newSeverity != null ? newSeverity : severity,
                newCooldownSeconds,
                newRecoveryConfig != null ? newRecoveryConfig : RecoveryConfig.defaultFor(ruleType, newThreshold != null ? newThreshold : thresholdConfig),
                suppressedUntil,
                revision + 1,
                createdBy,
                createdAt,
                now,
                version
        );
    }

    public DetectionRule withStatus(RuleStatus targetStatus, Instant now) {
        if (status == RuleStatus.ARCHIVED && targetStatus != RuleStatus.ARCHIVED) {
            throw new InvalidDetectionRuleException("Archived rules cannot be re-enabled");
        }
        return new DetectionRule(
                id, projectId, serviceId, name, description, ruleType, targetStatus, environment,
                conditions, groupingStrategy, thresholdConfig, windowSeconds, minimumSamples,
                severity, cooldownSeconds, recoveryConfig, suppressedUntil, revision,
                createdBy, createdAt, now, version
        );
    }

    public DetectionRule withSuppressedUntil(Instant until, Instant now) {
        return new DetectionRule(
                id, projectId, serviceId, name, description, ruleType, status, environment,
                conditions, groupingStrategy, thresholdConfig, windowSeconds, minimumSamples,
                severity, cooldownSeconds, recoveryConfig, until, revision,
                createdBy, createdAt, now, version
        );
    }
}
