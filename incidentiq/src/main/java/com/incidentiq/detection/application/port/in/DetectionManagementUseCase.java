package com.incidentiq.detection.application.port.in;

import com.incidentiq.detection.application.command.CreateDetectionRuleCommand;
import com.incidentiq.detection.application.command.SimulateDetectionRuleCommand;
import com.incidentiq.detection.application.command.UpdateDetectionRuleCommand;
import com.incidentiq.detection.application.query.ListDetectionCandidatesQuery;
import com.incidentiq.detection.application.result.DetectionCandidateResult;
import com.incidentiq.detection.application.result.DetectionRuleResult;
import com.incidentiq.detection.application.result.RuleSimulationResult;
import com.incidentiq.detection.domain.model.DetectionEvidence;
import com.incidentiq.detection.domain.model.RuleStatus;
import com.incidentiq.detection.domain.model.RuleType;
import com.incidentiq.common.response.PagedResponse;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface DetectionManagementUseCase {

    DetectionRuleResult createRule(CreateDetectionRuleCommand command);

    DetectionRuleResult updateRule(UpdateDetectionRuleCommand command);

    DetectionRuleResult enableRule(UUID projectId, UUID ruleId, UUID actingUserId);

    DetectionRuleResult disableRule(UUID projectId, UUID ruleId, UUID actingUserId);

    DetectionRuleResult archiveRule(UUID projectId, UUID ruleId, UUID actingUserId);

    DetectionRuleResult suppressRule(UUID projectId, UUID ruleId, UUID actingUserId, Instant suppressedUntil);

    List<DetectionRuleResult> initializeDefaultRules(UUID projectId, UUID actingUserId);

    DetectionRuleResult getRule(UUID projectId, UUID ruleId, UUID actingUserId);

    PagedResponse<DetectionRuleResult> listRules(
            UUID projectId,
            UUID actingUserId,
            RuleType ruleType,
            RuleStatus status,
            int page,
            int size
    );

    RuleSimulationResult simulateRule(SimulateDetectionRuleCommand command);

    PagedResponse<DetectionCandidateResult> listCandidates(ListDetectionCandidatesQuery query);

    DetectionCandidateResult getCandidate(UUID projectId, UUID candidateId, UUID actingUserId);

    List<DetectionEvidence> getCandidateEvidence(UUID projectId, UUID candidateId, UUID actingUserId);
}
