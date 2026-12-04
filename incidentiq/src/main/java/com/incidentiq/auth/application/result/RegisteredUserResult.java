package com.incidentiq.auth.application.result;

import com.incidentiq.user.domain.model.User;
import com.incidentiq.user.domain.model.UserStatus;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public record RegisteredUserResult(
        UUID id,
        String firstName,
        String lastName,
        String email,
        UserStatus status,
        Set<String> roles,
        Instant createdAt
) {
    public static RegisteredUserResult from(User user) {
        return new RegisteredUserResult(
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
