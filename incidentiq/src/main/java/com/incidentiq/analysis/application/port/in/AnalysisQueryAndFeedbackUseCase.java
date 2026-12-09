package com.incidentiq.analysis.application.port.in;

import com.incidentiq.analysis.application.command.SubmitFeedbackCommand;
import com.incidentiq.analysis.domain.model.AnalysisFeedback;
import com.incidentiq.analysis.domain.model.EvidenceReference;
import com.incidentiq.analysis.domain.model.InvestigationResult;
import com.incidentiq.common.response.PagedResponse;
import java.util.List;
import java.util.UUID;

public interface AnalysisQueryAndFeedbackUseCase {

    PagedResponse<InvestigationResult> listAnalyses(
            UUID projectId, UUID incidentId, UUID actingUserId, int page, int size
    );

    InvestigationResult getAnalysis(UUID projectId, UUID incidentId, UUID analysisId, UUID actingUserId);

    List<EvidenceReference> getAnalysisEvidence(UUID projectId, UUID incidentId, UUID analysisId, UUID actingUserId);

    AnalysisFeedback submitFeedback(SubmitFeedbackCommand command);

    List<AnalysisFeedback> listFeedback(UUID projectId, UUID incidentId, UUID analysisId, UUID actingUserId);
}
