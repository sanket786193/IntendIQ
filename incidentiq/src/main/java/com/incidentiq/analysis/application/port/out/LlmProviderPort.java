package com.incidentiq.analysis.application.port.out;

import com.incidentiq.analysis.application.result.StructuredAiOutput;
import com.incidentiq.analysis.domain.model.LlmProvider;
import com.incidentiq.analysis.domain.model.UsageSource;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

public interface LlmProviderPort {

    boolean supports(LlmProvider provider);

    LlmProviderResponse investigate(LlmProviderRequest request);

    record LlmProviderRequest(
            UUID jobId,
            UUID projectId,
            UUID incidentId,
            LlmProvider provider,
            String modelName,
            String systemPrompt,
            String userPrompt,
            int maxOutputTokens,
            Duration timeout,
            boolean toolsEnabled,
            int maxToolCalls,
            List<String> registeredEvidenceIds,
            String contextHash
    ) {
    }

    record LlmProviderResponse(
            String rawJson,
            StructuredAiOutput structuredOutput,
            Long inputTokens,
            Long outputTokens,
            Long totalTokens,
            UsageSource usageSource,
            String providerRequestId,
            int toolCallsCount
    ) {
    }
}
