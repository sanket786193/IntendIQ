package com.incidentiq.analysis.application.port.in;

import java.util.UUID;

public interface ExecuteInvestigationUseCase {

    int processPendingBatch(String workerId);

    boolean executeJobById(UUID jobId, String workerId);

    int recoverExpiredLeases();
}
