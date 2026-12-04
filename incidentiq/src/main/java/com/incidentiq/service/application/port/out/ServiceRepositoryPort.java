package com.incidentiq.service.application.port.out;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.service.application.query.ListServicesQuery;
import com.incidentiq.service.domain.model.MonitoredService;
import com.incidentiq.service.domain.model.ServiceEnvironment;
import com.incidentiq.service.domain.model.ServiceId;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface ServiceRepositoryPort {

    boolean existsByProjectAndSlugAndEnvironment(UUID projectId, String slug, ServiceEnvironment environment);

    boolean existsByIdAndProjectId(UUID serviceId, UUID projectId);

    Map<UUID, String> findNamesByProjectIdAndIdIn(UUID projectId, Collection<UUID> serviceIds);

    MonitoredService saveNew(MonitoredService service);

    MonitoredService update(MonitoredService service);

    Optional<MonitoredService> findById(ServiceId serviceId);

    Optional<MonitoredService> findByIdAndProjectId(ServiceId serviceId, UUID projectId);

    Optional<MonitoredService> findByIdAndProjectIdForUpdate(ServiceId serviceId, UUID projectId);

    PagedResponse<MonitoredService> findByProject(ListServicesQuery query);
}
