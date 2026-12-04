package com.incidentiq.service.application.port.in;

import com.incidentiq.service.application.result.ServiceResult;
import java.util.UUID;

public interface DisableServiceUseCase {

    ServiceResult disable(UUID projectId, UUID serviceId, UUID actingUserId);
}
