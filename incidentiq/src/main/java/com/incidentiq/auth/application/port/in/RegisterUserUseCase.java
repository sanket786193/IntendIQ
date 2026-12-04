package com.incidentiq.auth.application.port.in;

import com.incidentiq.auth.application.command.RegisterUserCommand;
import com.incidentiq.auth.application.result.RegisteredUserResult;

public interface RegisterUserUseCase {

    RegisteredUserResult register(RegisterUserCommand command);
}
