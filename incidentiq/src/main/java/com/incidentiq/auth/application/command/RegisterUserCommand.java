package com.incidentiq.auth.application.command;

public record RegisterUserCommand(
        String firstName,
        String lastName,
        String email,
        String password,
        String clientIp
) {
}
