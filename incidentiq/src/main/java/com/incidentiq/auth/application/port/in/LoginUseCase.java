package com.incidentiq.auth.application.port.in;

import com.incidentiq.auth.application.command.LoginCommand;
import com.incidentiq.auth.application.result.AuthTokensResult;

public interface LoginUseCase {

    AuthTokensResult login(LoginCommand command);
}
