package com.incidentiq.demo.infrastructure.web.controller;

import com.incidentiq.common.response.ProblemDetailFactory;
import com.incidentiq.demo.application.port.in.DemoSessionUseCase;
import com.incidentiq.demo.application.port.in.DemoSessionUseCase.CreatedDemoSession;
import com.incidentiq.demo.domain.model.DemoModels.DemoKnowledgeDoc;
import com.incidentiq.demo.domain.model.DemoModels.DemoSessionSnapshot;
import com.incidentiq.demo.domain.model.DemoScenarioType;
import com.incidentiq.demo.domain.model.DemoWorkspaceException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Isolated public interactive demonstration controller. Activated solely when
 * {@code incidentiq.demo.enabled=true} and scoped strictly to ephemeral synthetic demo sessions.
 */
@RestController
@RequestMapping("/api/v1/demo")
@ConditionalOnProperty(prefix = "incidentiq.demo", name = "enabled", havingValue = "true")
public class DemoController {

    public static final String DEMO_TOKEN_HEADER = "X-IncidentIQ-Demo-Token";

    private final DemoSessionUseCase demoUseCase;

    public DemoController(DemoSessionUseCase demoUseCase) {
        this.demoUseCase = demoUseCase;
    }

    @PostMapping("/sessions")
    public ResponseEntity<CreatedDemoSession> createSession(HttpServletRequest request) {
        CreatedDemoSession created = demoUseCase.createSession(request.getRemoteAddr());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/sessions/{sessionId}")
    public ResponseEntity<DemoSessionSnapshot> getSession(
            @PathVariable UUID sessionId,
            @RequestHeader(name = DEMO_TOKEN_HEADER, required = false) String demoToken
    ) {
        return ResponseEntity.ok(demoUseCase.getSnapshot(sessionId, demoToken));
    }

    @PostMapping("/sessions/{sessionId}/simulate")
    public ResponseEntity<DemoSessionSnapshot> simulate(
            @PathVariable UUID sessionId,
            @RequestHeader(name = DEMO_TOKEN_HEADER, required = false) String demoToken,
            @Valid @RequestBody SimulateScenarioRequest body,
            HttpServletRequest request
    ) {
        DemoScenarioType scenario = DemoScenarioType.fromString(body.scenario());
        return ResponseEntity.ok(demoUseCase.simulateScenario(sessionId, demoToken, scenario, request.getRemoteAddr()));
    }

    @PostMapping("/sessions/{sessionId}/incidents/{incidentId}/analyze")
    public ResponseEntity<DemoSessionSnapshot> analyzeIncident(
            @PathVariable UUID sessionId,
            @PathVariable UUID incidentId,
            @RequestHeader(name = DEMO_TOKEN_HEADER, required = false) String demoToken
    ) {
        return ResponseEntity.ok(demoUseCase.triggerDeterministicAnalysis(sessionId, demoToken, incidentId));
    }

    @PostMapping("/sessions/{sessionId}/incidents/{incidentId}/transition")
    public ResponseEntity<DemoSessionSnapshot> transitionIncident(
            @PathVariable UUID sessionId,
            @PathVariable UUID incidentId,
            @RequestHeader(name = DEMO_TOKEN_HEADER, required = false) String demoToken,
            @Valid @RequestBody TransitionDemoIncidentRequest body
    ) {
        return ResponseEntity.ok(demoUseCase.transitionIncident(sessionId, demoToken, incidentId, body.action(), body.summary()));
    }

    @GetMapping("/sessions/{sessionId}/knowledge")
    public ResponseEntity<List<DemoKnowledgeDoc>> searchKnowledge(
            @PathVariable UUID sessionId,
            @RequestHeader(name = DEMO_TOKEN_HEADER, required = false) String demoToken,
            @RequestParam(required = false) String query
    ) {
        return ResponseEntity.ok(demoUseCase.searchKnowledge(sessionId, demoToken, query));
    }

    @DeleteMapping("/sessions/{sessionId}")
    public ResponseEntity<Void> deleteSession(
            @PathVariable UUID sessionId,
            @RequestHeader(name = DEMO_TOKEN_HEADER, required = false) String demoToken
    ) {
        demoUseCase.deleteSession(sessionId, demoToken);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(DemoWorkspaceException.class)
    public ResponseEntity<ProblemDetail> handleDemoException(DemoWorkspaceException ex, HttpServletRequest request) {
        HttpStatus status = switch (ex.reason()) {
            case NOT_FOUND, EXPIRED -> HttpStatus.NOT_FOUND;
            case FORBIDDEN -> HttpStatus.FORBIDDEN;
            case RATE_LIMITED, QUOTA_EXCEEDED -> HttpStatus.TOO_MANY_REQUESTS;
            case VALIDATION -> HttpStatus.BAD_REQUEST;
        };
        ProblemDetail problem = ProblemDetailFactory.create(status, ex.getMessage(), request.getRequestURI());
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(status);
        if (ex.retryAfterSeconds() > 0) {
            builder.header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.retryAfterSeconds()));
        }
        return builder.body(problem);
    }

    public record SimulateScenarioRequest(@NotBlank String scenario) {
    }

    public record TransitionDemoIncidentRequest(@NotBlank String action, @Size(max = 500) String summary) {
    }
}
