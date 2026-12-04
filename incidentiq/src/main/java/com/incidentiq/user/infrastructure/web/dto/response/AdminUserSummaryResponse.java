package com.incidentiq.user.infrastructure.web.dto.response;

import com.incidentiq.user.application.result.UserSummaryResult;
import com.incidentiq.user.domain.model.UserStatus;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record AdminUserSummaryResponse(
        UUID id,
        String firstName,
        String lastName,
        String email,
        UserStatus status,
        Set<String> roles,
        Instant createdAt
) {
    public static AdminUserSummaryResponse from(UserSummaryResult result) {
        return new AdminUserSummaryResponse(
                result.id(),
                result.firstName(),
                result.lastName(),
                result.email(),
                result.status(),
                result.roles(),
                result.createdAt()
        );
    }
}
