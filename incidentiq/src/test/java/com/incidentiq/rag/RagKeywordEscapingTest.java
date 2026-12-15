package com.incidentiq.rag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.incidentiq.rag.infrastructure.persistence.adapter.JdbcKnowledgeRepositoryAdapter;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import tools.jackson.databind.ObjectMapper;

class RagKeywordEscapingTest {

    @Test
    @SuppressWarnings("unchecked")
    void keywordSearchEscapesSqlLikeWildcardsAndAppendsEscapeClause() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        NamedParameterJdbcTemplate namedJdbc = mock(NamedParameterJdbcTemplate.class);
        when(namedJdbc.query(any(String.class), any(MapSqlParameterSource.class), any(RowMapper.class)))
                .thenReturn(List.of());

        JdbcKnowledgeRepositoryAdapter adapter =
                new JdbcKnowledgeRepositoryAdapter(jdbc, namedJdbc, new ObjectMapper());

        adapter.keywordSearch(UUID.randomUUID(), "100%_error\\path", null, null, Set.of(), 10);

        ArgumentCaptor<String> sqlCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<MapSqlParameterSource> paramsCaptor = ArgumentCaptor.forClass(MapSqlParameterSource.class);
        verify(namedJdbc).query(sqlCaptor.capture(), paramsCaptor.capture(), any(RowMapper.class));

        assertThat(sqlCaptor.getValue())
                .contains("c.content ILIKE :likeTerm ESCAPE '\\'")
                .contains("d.title ILIKE :likeTerm ESCAPE '\\'");
        assertThat(paramsCaptor.getValue().getValue("likeTerm"))
                .isEqualTo("%100\\%\\_error\\\\path%");
    }
}
