package com.incidentiq.analysis.application.port.in;

import com.incidentiq.analysis.application.command.RequestManualInvestigationCommand;
import com.incidentiq.analysis.application.command.ScheduleAutomaticInvestigationCommand;
import com.incidentiq.analysis.domain.model.InvestigationJob;
import java.util.UUID;

public interface RequestInvestigationUseCase {

    SchedulingOutcome scheduleAutomatic(ScheduleAutomaticInvestigationCommand command);

    InvestigationJob requestManual(RequestManualInvestigationCommand command);

    InvestigationJob getJob(UUID projectId, UUID incidentId, UUID jobId, UUID actingUserId);

    InvestigationJob cancelJob(UUID projectId, UUID incidentId, UUID jobId, UUID actingUserId, String reason);

    InvestigationJob retryJob(UUID projectId, UUID incidentId, UUID jobId, UUID actingUserId);

    enum SchedulingOutcome {
        SCHEDULED,
        DUPLICATE_EVENT,
        DUPLICATE_JOB,
        SKIPPED_DISABLED,
        SKIPPED_SEVERITY
    }
}
