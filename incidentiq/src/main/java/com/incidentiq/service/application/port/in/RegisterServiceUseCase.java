package com.incidentiq.service.application.port.in;

import com.incidentiq.service.application.command.RegisterServiceCommand;
import com.incidentiq.service.application.result.ServiceResult;

public interface RegisterServiceUseCase {

    ServiceResult register(RegisterServiceCommand command);
}
