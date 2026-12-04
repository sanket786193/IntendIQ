package com.incidentiq.messaging.infrastructure.replay;

import com.incidentiq.messaging.application.port.in.ReplayFailedEventUseCase;
import com.incidentiq.messaging.application.port.in.ReplayFailedEventUseCase.ReplayResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administrative endpoint for controlled replay of permanently failed outbox events.
 * Restricted strictly to {@code ADMIN} global role via both filter chain and method security.
 */
@RestController
@RequestMapping("/api/v1/admin/messaging/replay")
public class AdminEventReplayController {

    private final ReplayFailedEventUseCase replayUseCase;

    public AdminEventReplayController(ReplayFailedEventUseCase replayUseCase) {
        this.replayUseCase = replayUseCase;
    }

    @PostMapping("/{outboxEventId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ReplayEventResponse> replayFailedOutboxEvent(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID outboxEventId,
            @Valid @RequestBody ReplayEventRequest request
    ) {
        ReplayResult result = replayUseCase.replayFailedOutboxEvent(
                outboxEventId,
                UUID.fromString(jwt.getSubject()),
                request.reason().trim()
        );
        return ResponseEntity.ok(ReplayEventResponse.from(result));
    }

    public record ReplayEventRequest(
            @NotBlank @Size(max = 250) String reason
    ) {
    }

    public record ReplayEventResponse(
            UUID outboxEventId,
            UUID eventId,
            String topic,
            String status,
            boolean skippedAlreadyProcessed,
            int replayCount
    ) {
        static ReplayEventResponse from(ReplayResult result) {
            return new ReplayEventResponse(
                    result.outboxEventId(),
                    result.eventId(),
                    result.topic(),
                    result.status(),
                    result.skippedAlreadyProcessed(),
                    result.replayCount()
            );
        }
    }
}
