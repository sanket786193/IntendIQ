package com.incidentiq.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.incidentiq.audit.application.port.out.ResourceAuditRepositoryPort;
import com.incidentiq.audit.application.usecase.ResourceAuditService;
import com.incidentiq.audit.domain.model.AuditOutcome;
import com.incidentiq.audit.domain.model.ResourceAuditAction;
import com.incidentiq.audit.domain.model.ResourceAuditRecord;
import com.incidentiq.common.response.PagedResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.MDC;

class ResourceAuditServiceTest {

    @Test
    void stripsSensitiveKeysAndCapturesCorrelationIdAndBoundsQueries() {
        ResourceAuditRepositoryPort repo = mock(ResourceAuditRepositoryPort.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-07T12:00:00Z"), ZoneOffset.UTC);
        ResourceAuditService service = new ResourceAuditService(repo, clock);

        UUID actorId = UUID.randomUUID();
        UUID projectId = UUID.randomUUID();
        UUID resourceId = UUID.randomUUID();

        MDC.put("correlationId", "corr-audit-123");
        try {
            service.record(
                    actorId, projectId, null,
                    ResourceAuditAction.SERVICE_CREDENTIAL_CREATED,
                    "SERVICE_CREDENTIAL", resourceId, AuditOutcome.SUCCESS,
                    Map.of(
                            "credentialName", "log-shipper",
                            "apiKey", "iiq_prod_secret",
                            "token", "jwt-secret",
                            "password", "raw-pass",
                            "authorization", "Bearer xyz"
                    )
            );
        } finally {
            MDC.clear();
        }

        ArgumentCaptor<ResourceAuditRecord> captor = ArgumentCaptor.forClass(ResourceAuditRecord.class);
        verify(repo).save(captor.capture());
        ResourceAuditRecord saved = captor.getValue();
        assertThat(saved.correlationId()).isEqualTo("corr-audit-123");
        assertThat(saved.metadata()).containsEntry("credentialName", "log-shipper");
        assertThat(saved.metadata()).doesNotContainKeys("apiKey", "token", "password", "authorization");

        when(repo.findByProjectId(projectId, 0, 100)).thenReturn(new PagedResponse<>(List.of(saved), 0, 100, 1, 1, true, true));
        PagedResponse<ResourceAuditRecord> page = service.listProjectAuditLogs(projectId, -1, 500);
        assertThat(page.content()).hasSize(1);
    }
}
