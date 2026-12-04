package com.incidentiq.auth.application.command;

import com.incidentiq.user.domain.model.UserId;

public record ChangePasswordCommand(
        UserId userId,
        String currentPassword,
        String newPassword
) {
}
