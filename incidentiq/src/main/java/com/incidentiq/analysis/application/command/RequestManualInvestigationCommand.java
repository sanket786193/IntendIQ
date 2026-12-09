package com.incidentiq.analysis.application.command;

import com.incidentiq.analysis.domain.model.InvestigationType;
import java.util.UUID;

public record RequestManualInvestigationCommand(
        UUID projectId,
        UUID incidentId,
        UUID actingUserId,
        InvestigationType investigationType,
        boolean includeTimeline,
        boolean includeRelatedTraceLogs,
        String reason,
        String idempotencyKey
) {
}
