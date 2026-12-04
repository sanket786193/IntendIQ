package com.incidentiq.detection.infrastructure.web.controller;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.detection.application.command.CreateDetectionRuleCommand;
import com.incidentiq.detection.application.command.SimulateDetectionRuleCommand;
import com.incidentiq.detection.application.command.UpdateDetectionRuleCommand;
import com.incidentiq.detection.application.port.in.DetectionManagementUseCase;
import com.incidentiq.detection.application.result.DetectionRuleResult;
import com.incidentiq.detection.domain.exception.InvalidDetectionRuleException;
import com.incidentiq.detection.domain.model.GroupingStrategy;
import com.incidentiq.detection.domain.model.IncidentSeverity;
import com.incidentiq.detection.domain.model.RecoveryConfig;
import com.incidentiq.detection.domain.model.RuleCondition;
import com.incidentiq.detection.domain.model.RuleStatus;
import com.incidentiq.detection.domain.model.RuleType;
import com.incidentiq.detection.domain.model.ThresholdConfig;
import com.incidentiq.detection.infrastructure.web.dto.request.CreateDetectionRuleRequest;
import com.incidentiq.detection.infrastructure.web.dto.request.SimulateDetectionRuleRequest;
import com.incidentiq.detection.infrastructure.web.dto.request.SuppressDetectionRuleRequest;
import com.incidentiq.detection.infrastructure.web.dto.request.UpdateDetectionRuleRequest;
import com.incidentiq.detection.infrastructure.web.dto.response.DetectionRuleResponse;
import com.incidentiq.detection.infrastructure.web.dto.response.RuleSimulationResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/projects/{projectId}/detection-rules")
public class DetectionRuleController {

    private final DetectionManagementUseCase managementUseCase;

    public DetectionRuleController(DetectionManagementUseCase managementUseCase) {
        this.managementUseCase = managementUseCase;
    }

    @PostMapping
    public ResponseEntity<DetectionRuleResponse> createRule(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @Valid @RequestBody CreateDetectionRuleRequest request
    ) {
        RuleType type = request.toRuleType();
        ThresholdConfig tc = request.toThresholdConfig();
        DetectionRuleResult result = managementUseCase.createRule(new CreateDetectionRuleCommand(
                projectId,
                UUID.fromString(jwt.getSubject()),
                request.serviceId(),
                request.name(),
                request.description(),
                type,
                request.environment(),
                request.toRuleCondition(),
                request.toGroupingStrategy(),
                tc,
                request.windowSeconds() != null ? request.windowSeconds() : 60,
                request.minimumSamples() != null ? request.minimumSamples() : 1,
                request.toSeverity(),
                request.cooldownSeconds() != null ? request.cooldownSeconds() : 300,
                request.toRecoveryConfig(type, tc)
        ));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(result.id())
                .toUri();
        return ResponseEntity.created(location).body(DetectionRuleResponse.from(result));
    }

    @PostMapping("/defaults")
    public ResponseEntity<List<DetectionRuleResponse>> initializeDefaults(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId
    ) {
        List<DetectionRuleResponse> list = managementUseCase
                .initializeDefaultRules(projectId, UUID.fromString(jwt.getSubject()))
                .stream()
                .map(DetectionRuleResponse::from)
                .toList();
        return ResponseEntity.ok(list);
    }

    @GetMapping
    public ResponseEntity<PagedResponse<DetectionRuleResponse>> listRules(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        RuleType parsedType = (type == null || type.isBlank()) ? null : RuleType.fromString(type);
        RuleStatus parsedStatus;
        try {
            parsedStatus = (status == null || status.isBlank())
                    ? null
                    : RuleStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new InvalidDetectionRuleException("Unsupported rule status: " + status);
        }

        PagedResponse<DetectionRuleResult> res = managementUseCase.listRules(
                projectId, UUID.fromString(jwt.getSubject()), parsedType, parsedStatus, page, size
        );
        PagedResponse<DetectionRuleResponse> mapped = new PagedResponse<>(
                res.content().stream().map(DetectionRuleResponse::from).toList(),
                res.page(), res.size(), res.totalElements(), res.totalPages(), res.first(), res.last()
        );
        return ResponseEntity.ok(mapped);
    }

    @GetMapping("/{ruleId}")
    public ResponseEntity<DetectionRuleResponse> getRule(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID ruleId
    ) {
        DetectionRuleResult res = managementUseCase.getRule(projectId, ruleId, UUID.fromString(jwt.getSubject()));
        return ResponseEntity.ok(DetectionRuleResponse.from(res));
    }

    @PatchMapping("/{ruleId}")
    public ResponseEntity<DetectionRuleResponse> updateRule(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID ruleId,
            @Valid @RequestBody UpdateDetectionRuleRequest request
    ) {
        RuleCondition cond = request.conditions() == null ? null : new RuleCondition(
                request.conditions().levels(),
                request.conditions().exceptionTypes(),
                request.conditions().criticalExceptions(),
                request.conditions().messageContains(),
                request.conditions().eventCategory(),
                request.conditions().failureHttpStatuses()
        );
        boolean hasThreshold = request.threshold() != null || request.thresholdPercent() != null
                || request.latencyThresholdMs() != null || request.minimumViolations() != null
                || request.escalationMultiplier() != null;
        ThresholdConfig tc = hasThreshold
                ? new ThresholdConfig(request.threshold(), request.thresholdPercent(), request.latencyThresholdMs(),
                request.minimumViolations(), request.escalationMultiplier())
                : null;
        RecoveryConfig rc = request.recovery() == null ? null : new RecoveryConfig(
                request.recovery().recoveryThreshold() != null ? request.recovery().recoveryThreshold() : 0.0,
                request.recovery().recoveryDurationSeconds() != null ? request.recovery().recoveryDurationSeconds() : 60,
                request.recovery().minimumRecoverySamples() != null ? request.recovery().minimumRecoverySamples() : 1
        );

        DetectionRuleResult res = managementUseCase.updateRule(new UpdateDetectionRuleCommand(
                projectId,
                ruleId,
                UUID.fromString(jwt.getSubject()),
                request.serviceId(),
                request.name(),
                request.description(),
                request.environment(),
                cond,
                request.groupBy() == null ? null : GroupingStrategy.fromString(request.groupBy()),
                tc,
                request.windowSeconds(),
                request.minimumSamples(),
                request.severity() == null ? null : IncidentSeverity.fromString(request.severity()),
                request.cooldownSeconds(),
                rc
        ));
        return ResponseEntity.ok(DetectionRuleResponse.from(res));
    }

    @PostMapping("/{ruleId}/enable")
    public ResponseEntity<DetectionRuleResponse> enableRule(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID ruleId
    ) {
        return ResponseEntity.ok(DetectionRuleResponse.from(
                managementUseCase.enableRule(projectId, ruleId, UUID.fromString(jwt.getSubject()))
        ));
    }

    @PostMapping("/{ruleId}/disable")
    public ResponseEntity<DetectionRuleResponse> disableRule(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID ruleId
    ) {
        return ResponseEntity.ok(DetectionRuleResponse.from(
                managementUseCase.disableRule(projectId, ruleId, UUID.fromString(jwt.getSubject()))
        ));
    }

    @PostMapping("/{ruleId}/archive")
    public ResponseEntity<DetectionRuleResponse> archiveRule(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID ruleId
    ) {
        return ResponseEntity.ok(DetectionRuleResponse.from(
                managementUseCase.archiveRule(projectId, ruleId, UUID.fromString(jwt.getSubject()))
        ));
    }

    @PostMapping("/{ruleId}/suppress")
    public ResponseEntity<DetectionRuleResponse> suppressRule(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID ruleId,
            @RequestBody(required = false) SuppressDetectionRuleRequest request
    ) {
        return ResponseEntity.ok(DetectionRuleResponse.from(
                managementUseCase.suppressRule(
                        projectId,
                        ruleId,
                        UUID.fromString(jwt.getSubject()),
                        request != null ? request.suppressedUntil() : null
                )
        ));
    }

    @PostMapping("/{ruleId}/simulate")
    public ResponseEntity<RuleSimulationResponse> simulateRule(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId,
            @PathVariable UUID ruleId,
            @Valid @RequestBody SimulateDetectionRuleRequest request
    ) {
        return ResponseEntity.ok(RuleSimulationResponse.from(
                managementUseCase.simulateRule(new SimulateDetectionRuleCommand(
                        projectId,
                        ruleId,
                        UUID.fromString(jwt.getSubject()),
                        request.startTime(),
                        request.endTime(),
                        request.maximumEvents()
                ))
        ));
    }
}
