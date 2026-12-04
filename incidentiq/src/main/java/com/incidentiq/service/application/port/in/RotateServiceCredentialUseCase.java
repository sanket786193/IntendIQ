package com.incidentiq.service.application.port.in;

import com.incidentiq.service.application.command.RotateServiceCredentialCommand;
import com.incidentiq.service.application.result.GeneratedServiceCredentialResult;

public interface RotateServiceCredentialUseCase {

    GeneratedServiceCredentialResult rotate(RotateServiceCredentialCommand command);
}
