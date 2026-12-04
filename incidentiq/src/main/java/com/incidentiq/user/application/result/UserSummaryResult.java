package com.incidentiq.user.application.result;

import com.incidentiq.user.domain.model.User;
import com.incidentiq.user.domain.model.UserStatus;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Minimal administrative user summary read model (excludes credentials/hashes).
 */
public record UserSummaryResult(
        UUID id,
        String firstName,
        String lastName,
        String email,
        UserStatus status,
        Set<String> roles,
        Instant createdAt
) {
    public static UserSummaryResult from(User user) {
        return new UserSummaryResult(
                user.getId().value(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail().value(),
                user.getStatus(),
                user.getRoles().stream().map(Enum::name).collect(Collectors.toUnmodifiableSet()),
                user.getCreatedAt()
        );
    }
}
