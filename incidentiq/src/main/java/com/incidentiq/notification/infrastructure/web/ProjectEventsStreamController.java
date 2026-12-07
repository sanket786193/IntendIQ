package com.incidentiq.notification.infrastructure.web;

import com.incidentiq.notification.infrastructure.sse.SseNotificationBrokerAdapter;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Authenticated, project-scoped Server-Sent Events (SSE) stream.
 * Authentication uses the {@code Authorization: Bearer <jwt>} header cleanly (never URL query tokens).
 */
@RestController
@RequestMapping("/api/v1/projects/{projectId}/events")
public class ProjectEventsStreamController {

    private final SseNotificationBrokerAdapter sseBroker;

    public ProjectEventsStreamController(SseNotificationBrokerAdapter sseBroker) {
        this.sseBroker = sseBroker;
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamProjectEvents(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID projectId
    ) {
        return sseBroker.openEmitter(projectId, UUID.fromString(jwt.getSubject()));
    }
}
