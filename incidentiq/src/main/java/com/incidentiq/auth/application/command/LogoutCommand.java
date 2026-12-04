package com.incidentiq.auth.application.command;

import com.incidentiq.user.domain.model.UserId;

public record LogoutCommand(
        UserId authenticatedUserId,
        String refreshToken
) {
}
