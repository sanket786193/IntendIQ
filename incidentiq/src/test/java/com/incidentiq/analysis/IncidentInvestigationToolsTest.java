package com.incidentiq.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.incidentiq.analysis.application.port.in.IncidentToolQueryUseCase;
import com.incidentiq.analysis.infrastructure.ai.tool.IncidentInvestigationTools;
import com.incidentiq.analysis.infrastructure.ai.tool.IncidentInvestigationTools.ToolSession;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.execution.ToolExecutionException;

class IncidentInvestigationToolsTest {

    @Test
    void bindsScopedProjectAndIncidentIdsAndEnforcesMaxToolCallCap() {
        IncidentToolQueryUseCase toolQuery = mock(IncidentToolQueryUseCase.class);
        IncidentInvestigationTools tools = new IncidentInvestigationTools(toolQuery);
        UUID projectId = UUID.randomUUID();
        UUID incidentId = UUID.randomUUID();

        when(toolQuery.getIncidentDetails(projectId, incidentId)).thenReturn("INC-101 DB timeout");
        when(toolQuery.searchIncidentLogs(eq(projectId), eq(incidentId), eq("ERROR"), eq("HikariPool"), eq(null), eq(5)))
                .thenReturn(List.of("log-1"));

        ToolSession session = tools.createScopedTools(projectId, incidentId, 2);
        assertThat(session.callbacks()).hasSize(6);

        ToolCallback detailsTool = session.callbacks().stream()
                .filter(c -> "getIncidentDetails".equals(c.getToolDefinition().name()))
                .findFirst().orElseThrow();
        ToolCallback logsTool = session.callbacks().stream()
                .filter(c -> "searchIncidentLogs".equals(c.getToolDefinition().name()))
                .findFirst().orElseThrow();

        String detailsResult = detailsTool.call("{}");
        assertThat(detailsResult).contains("INC-101");

        String logsResult = logsTool.call("{\"level\":\"ERROR\",\"keyword\":\"HikariPool\",\"limit\":5}");
        assertThat(logsResult).contains("log-1");
        verify(toolQuery).searchIncidentLogs(projectId, incidentId, "ERROR", "HikariPool", null, 5);

        // 3rd call must fail because maxCalls=2 (wrapped by Spring AI FunctionToolCallback in ToolExecutionException)
        assertThatThrownBy(() -> detailsTool.call("{}"))
                .isInstanceOf(ToolExecutionException.class)
                .hasMessageContaining("Tool call limit")
                .hasCauseInstanceOf(IllegalStateException.class);
    }
}
