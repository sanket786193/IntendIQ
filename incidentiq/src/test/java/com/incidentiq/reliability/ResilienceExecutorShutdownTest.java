package com.incidentiq.reliability;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.incidentiq.analysis.application.port.out.AnalysisConfigPort;
import com.incidentiq.analysis.infrastructure.resilience.ProviderResilienceGuard;
import com.incidentiq.rag.application.port.out.RagConfigPort;
import com.incidentiq.rag.infrastructure.embedding.config.EmbeddingResilienceGuard;
import java.time.Clock;
import org.junit.jupiter.api.Test;

class ResilienceExecutorShutdownTest {

    @Test
    void resilienceGuardsShutdownExecutorsCleanlyOnDestroy() {
        AnalysisConfigPort analysisConfig = mock(AnalysisConfigPort.class);
        when(analysisConfig.maxConcurrentJobs()).thenReturn(2);
        ProviderResilienceGuard llmGuard = new ProviderResilienceGuard(analysisConfig, Clock.systemUTC());

        RagConfigPort ragConfig = mock(RagConfigPort.class);
        when(ragConfig.embeddingMaxConcurrentRequests()).thenReturn(2);
        EmbeddingResilienceGuard embeddingGuard = new EmbeddingResilienceGuard(ragConfig, Clock.systemUTC());

        assertThat(llmGuard.isExecutorShutdown()).isFalse();
        assertThat(embeddingGuard.isExecutorShutdown()).isFalse();

        llmGuard.destroy();
        embeddingGuard.destroy();

        assertThat(llmGuard.isExecutorShutdown()).isTrue();
        assertThat(embeddingGuard.isExecutorShutdown()).isTrue();
    }
}
