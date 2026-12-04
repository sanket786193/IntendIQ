package com.incidentiq.detection.application.port.out;

import com.incidentiq.detection.domain.model.DetectionRule;
import com.incidentiq.detection.domain.model.RuleStatus;
import com.incidentiq.detection.domain.model.RuleType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DetectionRuleRepositoryPort {

    DetectionRule saveNew(DetectionRule rule);

    DetectionRule update(DetectionRule rule);

    Optional<DetectionRule> findByIdAndProjectId(UUID ruleId, UUID projectId);

    List<DetectionRule> findActiveByProjectId(UUID projectId);

    long countNonArchivedByProjectId(UUID projectId);

    boolean existsNonArchivedByProjectIdAndName(UUID projectId, String name);

    List<DetectionRule> findPageByProjectId(
            UUID projectId,
            RuleType ruleType,
            RuleStatus status,
            int page,
            int size
    );

    long countByProjectId(UUID projectId, RuleType ruleType, RuleStatus status);
}
