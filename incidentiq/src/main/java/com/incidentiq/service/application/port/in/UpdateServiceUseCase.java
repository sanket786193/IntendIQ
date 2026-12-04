package com.incidentiq.service.application.port.in;

import com.incidentiq.service.application.command.UpdateServiceCommand;
import com.incidentiq.service.application.result.ServiceResult;

public interface UpdateServiceUseCase {

    ServiceResult update(UpdateServiceCommand command);
}
