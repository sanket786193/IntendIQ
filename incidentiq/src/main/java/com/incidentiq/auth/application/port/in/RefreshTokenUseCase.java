package com.incidentiq.auth.application.port.in;

import com.incidentiq.auth.application.command.RefreshTokenCommand;
import com.incidentiq.auth.application.result.AuthTokensResult;

public interface RefreshTokenUseCase {

    AuthTokensResult refresh(RefreshTokenCommand command);
}
