package com.incidentiq.detection.application.registry;

import com.incidentiq.detection.domain.algorithm.SeverityClassifier;
import com.incidentiq.detection.domain.exception.UnsupportedRuleTypeException;
import com.incidentiq.detection.domain.model.RuleType;
import com.incidentiq.detection.domain.strategy.CriticalEventStrategy;
import com.incidentiq.detection.domain.strategy.DetectionStrategy;
import com.incidentiq.detection.domain.strategy.ErrorCountStrategy;
import com.incidentiq.detection.domain.strategy.ErrorRateStrategy;
import com.incidentiq.detection.domain.strategy.LatencyThresholdStrategy;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Deterministic registry mapping each {@link RuleType} to a single {@link DetectionStrategy}.
 * Rejects duplicate registrations for the same rule type at initialization time.
 */
@Component
public class DetectionStrategyRegistry {

    private final Map<RuleType, DetectionStrategy> strategies = new EnumMap<>(RuleType.class);

    public DetectionStrategyRegistry() {
        this(defaultStrategies());
    }

    public DetectionStrategyRegistry(List<DetectionStrategy> registered) {
        for (DetectionStrategy strategy : registered) {
            RuleType type = strategy.supportedType();
            if (strategies.containsKey(type)) {
                throw new IllegalStateException("Duplicate DetectionStrategy registered for RuleType=" + type);
            }
            strategies.put(type, strategy);
        }
    }

    public DetectionStrategy resolve(RuleType ruleType) {
        DetectionStrategy strategy = strategies.get(ruleType);
        if (strategy == null) {
            throw new UnsupportedRuleTypeException("No detection strategy registered for ruleType=" + ruleType);
        }
        return strategy;
    }

    private static List<DetectionStrategy> defaultStrategies() {
        SeverityClassifier severityClassifier = new SeverityClassifier();
        return List.of(
                new ErrorCountStrategy(severityClassifier),
                new ErrorRateStrategy(severityClassifier),
                new LatencyThresholdStrategy(severityClassifier),
                new CriticalEventStrategy()
        );
    }
}
