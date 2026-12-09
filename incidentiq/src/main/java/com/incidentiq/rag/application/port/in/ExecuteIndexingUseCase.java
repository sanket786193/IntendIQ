package com.incidentiq.rag.application.port.in;

import com.incidentiq.common.response.PagedResponse;
import com.incidentiq.rag.domain.model.IndexingJob;
import java.util.UUID;

public interface ExecuteIndexingUseCase {

    int processPendingBatch(String workerId);

    boolean executeJobById(UUID jobId, String workerId);

    int recoverExpiredLeases();

    PagedResponse<IndexingJob> listJobs(UUID projectId, UUID documentIdFilter, UUID actingUserId, int page, int size);

    IndexingJob getJob(UUID projectId, UUID jobId, UUID actingUserId);

    IndexingJob cancelJob(UUID projectId, UUID jobId, UUID actingUserId, String reason);

    IndexingJob retryJob(UUID projectId, UUID jobId, UUID actingUserId);
}
