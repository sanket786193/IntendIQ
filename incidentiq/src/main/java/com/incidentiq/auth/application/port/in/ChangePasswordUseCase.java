package com.incidentiq.auth.application.port.in;

import com.incidentiq.auth.application.command.ChangePasswordCommand;

public interface ChangePasswordUseCase {

    void changePassword(ChangePasswordCommand command);
}
