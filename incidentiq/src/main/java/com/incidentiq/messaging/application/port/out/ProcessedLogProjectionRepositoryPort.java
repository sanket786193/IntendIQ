package com.incidentiq.messaging.application.port.out;

import com.incidentiq.messaging.domain.model.ProcessedLogProjection;
import java.util.List;
import java.util.UUID;

public interface ProcessedLogProjectionRepositoryPort {

    void saveProjection(ProcessedLogProjection projection);

    List<ProcessedLogProjection> findRecentByProjectId(UUID projectId, int limit);
}
