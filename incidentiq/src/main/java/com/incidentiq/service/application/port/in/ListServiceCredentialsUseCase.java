package com.incidentiq.service.application.port.in;

import com.incidentiq.service.application.result.ServiceCredentialSummaryResult;
import java.util.List;
import java.util.UUID;

public interface ListServiceCredentialsUseCase {

    List<ServiceCredentialSummaryResult> listCredentials(UUID projectId, UUID serviceId, UUID actingUserId);
}
