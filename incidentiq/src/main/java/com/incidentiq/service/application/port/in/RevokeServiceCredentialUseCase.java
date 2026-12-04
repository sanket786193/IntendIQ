package com.incidentiq.service.application.port.in;

import com.incidentiq.service.application.command.RevokeServiceCredentialCommand;

public interface RevokeServiceCredentialUseCase {

    void revoke(RevokeServiceCredentialCommand command);
}
