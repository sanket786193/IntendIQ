package com.incidentiq.auth.application.port.in;

import com.incidentiq.auth.application.command.LogoutCommand;

public interface LogoutUseCase {

    void logout(LogoutCommand command);
}
