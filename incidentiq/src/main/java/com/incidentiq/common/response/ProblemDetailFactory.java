package com.incidentiq.common.response;

import java.net.URI;
import java.time.Instant;
import java.util.Map;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/**
 * Shared RFC 9457 Problem Details factory used by both MVC exception handling
 * and Spring Security filter-chain error handlers for consistent responses.
 */
public final class ProblemDetailFactory {

    public static final String CORRELATION_ID_MDC_KEY = "correlationId";
    public static final String CORRELATION_ID_HEADER = "X-Correlation-Id";

    private ProblemDetailFactory() {
    }

    public static ProblemDetail create(HttpStatus status, String detail, String instancePath) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("about:blank"));
        problem.setTitle(status.getReasonPhrase());
        if (instancePath != null && !instancePath.isBlank()) {
            problem.setInstance(URI.create(instancePath));
        }
        String correlationId = MDC.get(CORRELATION_ID_MDC_KEY);
        if (correlationId != null && !correlationId.isBlank()) {
            problem.setProperty("correlationId", correlationId);
        }
        problem.setProperty("timestamp", Instant.now().toString());
        return problem;
    }

    public static ProblemDetail create(
            HttpStatus status,
            String detail,
            String instancePath,
            Map<String, String> fieldErrors
    ) {
        ProblemDetail problem = create(status, detail, instancePath);
        if (fieldErrors != null && !fieldErrors.isEmpty()) {
            problem.setProperty("errors", fieldErrors);
        }
        return problem;
    }
}
