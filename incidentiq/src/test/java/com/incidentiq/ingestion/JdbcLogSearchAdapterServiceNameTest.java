package com.incidentiq.ingestion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.incidentiq.ingestion.application.query.SearchLogsQuery;
import com.incidentiq.ingestion.infrastructure.persistence.adapter.JdbcLogSearchAdapter;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import tools.jackson.databind.ObjectMapper;

class JdbcLogSearchAdapterServiceNameTest {

    @Test
    @SuppressWarnings("unchecked")
    void searchAndDetailQueriesJoinMonitoredServicesForServiceName() {
        NamedParameterJdbcTemplate jdbcTemplate = mock(NamedParameterJdbcTemplate.class);
        when(jdbcTemplate.query(any(String.class), any(MapSqlParameterSource.class), any(RowMapper.class)))
                .thenReturn(List.of());

        JdbcLogSearchAdapter adapter = new JdbcLogSearchAdapter(jdbcTemplate, new ObjectMapper());
        UUID projectId = UUID.randomUUID();
        UUID logId = UUID.randomUUID();

        adapter.search(
                new SearchLogsQuery(projectId, UUID.randomUUID(), null, null, null, null, null, null, null, "50%_hit", null, 20),
                null
        );
        adapter.findByIdAndProjectId(logId, projectId);

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        verify(jdbcTemplate, org.mockito.Mockito.times(2))
                .query(sqlCaptor.capture(), any(MapSqlParameterSource.class), any(RowMapper.class));

        List<String> queries = sqlCaptor.getAllValues();
        assertThat(queries.get(0))
                .contains("LEFT JOIN monitored_services s ON s.id = l.service_id")
                .contains("s.name AS service_name")
                .contains("LOWER(l.message) LIKE :keyword ESCAPE '\\'");
        assertThat(queries.get(1))
                .contains("LEFT JOIN monitored_services s ON s.id = l.service_id")
                .contains("s.name AS service_name");
    }
}
