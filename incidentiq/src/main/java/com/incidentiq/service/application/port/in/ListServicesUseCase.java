package com.incidentiq.service.application.port.in;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.service.application.query.ListServicesQuery;
import com.incidentiq.service.application.result.ServiceResult;

public interface ListServicesUseCase {

    PagedResponse<ServiceResult> listServices(ListServicesQuery query);
}
