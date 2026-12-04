package com.incidentiq.security.handler;

import com.incidentiq.audit.application.port.in.RecordAuthAuditUseCase;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.AuthAuditEventType;
import com.incidentiq.common.response.ProblemDetailFactory;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * Returns RFC 9457 Problem Details JSON for authorization failures (HTTP 403)
 * and records an {@code ACCESS_DENIED} security audit event.
 */
@Component
public class CustomAccessDeniedHandler implements AccessDeniedHandler {

    private final ObjectMapper objectMapper;
    private final RecordAuthAuditUseCase auditUseCase;

    public CustomAccessDeniedHandler(ObjectMapper objectMapper, RecordAuthAuditUseCase auditUseCase) {
        this.objectMapper = objectMapper;
        this.auditUseCase = auditUseCase;
    }

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException accessDeniedException
    ) throws IOException {
        UUID userId = resolveUserId();
        auditUseCase.record(
                userId,
                AuthAuditEventType.ACCESS_DENIED,
                AuditOutcome.DENIED,
                null,
                Map.of("path", request.getRequestURI(), "method", request.getMethod())
        );

        ProblemDetail problem = ProblemDetailFactory.create(
                HttpStatus.FORBIDDEN,
                "Insufficient permissions to access this resource",
                request.getRequestURI()
        );
        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), problem);
    }

    private UUID resolveUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt && jwt.getSubject() != null) {
            try {
                return UUID.fromString(jwt.getSubject());
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }
        return null;
    }
}
