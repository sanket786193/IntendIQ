package com.incidentiq.service.application.port.in;

import com.incidentiq.service.application.command.GenerateServiceCredentialCommand;
import com.incidentiq.service.application.result.GeneratedServiceCredentialResult;

public interface GenerateServiceCredentialUseCase {

    GeneratedServiceCredentialResult generate(GenerateServiceCredentialCommand command);
}
