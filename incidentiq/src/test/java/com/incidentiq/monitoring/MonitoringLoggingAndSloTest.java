package com.incidentiq.monitoring;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.LoggingEvent;
import com.incidentiq.monitoring.logging.StructuredJsonLogbackEncoder;
import com.incidentiq.monitoring.metrics.SloErrorBudgetMetrics;
import com.incidentiq.monitoring.web.HttpSloMetricsFilter;
import com.incidentiq.reliability.domain.SloDefinitions;
import com.incidentiq.reliability.infrastructure.executor.WorkloadBulkheadConfig;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class MonitoringLoggingAndSloTest {

    private static final ObjectMapper MAPPER = JsonMapper.builder().build();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void structuredJsonEncoderSanitizesSecretsCrlfAndPreservesMdcFields() throws Exception {
        StructuredJsonLogbackEncoder encoder = new StructuredJsonLogbackEncoder();
        encoder.start();

        MDC.put("correlationId", "corr-12345");
        MDC.put("traceId", "trace-abcdef");
        MDC.put("spanId", "span-999");

        Logger logger = (Logger) LoggerFactory.getLogger("com.incidentiq.TestLogger");
        LoggingEvent event = new LoggingEvent(
                Logger.FQCN,
                logger,
                Level.INFO,
                "Auth header Bearer eyJhbGciOiJSUzI1NiJ9.secretPayload\nnextLine forged entry password=mySecretValue123",
                null,
                null
        );

        String jsonLine = new String(encoder.encode(event), StandardCharsets.UTF_8);
        assertThat(jsonLine).endsWith("\n");
        JsonNode root = MAPPER.readTree(jsonLine);

        assertThat(root.get("level").asText()).isEqualTo("INFO");
        assertThat(root.get("correlationId").asText()).isEqualTo("corr-12345");
        assertThat(root.get("traceId").asText()).isEqualTo("trace-abcdef");
        assertThat(root.get("spanId").asText()).isEqualTo("span-999");

        String msg = root.get("message").asText();
        assertThat(msg).doesNotContain("\n").doesNotContain("secretPayload").doesNotContain("mySecretValue123");
        assertThat(msg).contains("[REDACTED]");
    }

    @Test
    void mdcTaskDecoratorPropagatesAndCleansUpContextAcrossThreads() throws Exception {
        TaskDecorator decorator = new WorkloadBulkheadConfig().mdcPropagatingTaskDecorator();
        MDC.put("correlationId", "corr-async-1");
        AtomicReference<String> capturedInWorker = new AtomicReference<>();

        Runnable wrapped = decorator.decorate(() -> capturedInWorker.set(MDC.get("correlationId")));
        MDC.clear();

        Thread worker = new Thread(() -> {
            MDC.put("correlationId", "stale-worker-value");
            wrapped.run();
            assertThat(MDC.get("correlationId")).isEqualTo("stale-worker-value");
            MDC.clear();
        });
        worker.start();
        worker.join();

        assertThat(capturedInWorker.get()).isEqualTo("corr-async-1");
    }

    @Test
    void sloFilterAndErrorBudgetTrackServerFailuresSeparatelyFromClientErrors() throws Exception {
        SimpleMeterRegistry registry = new SimpleMeterRegistry();
        SloErrorBudgetMetrics slo = new SloErrorBudgetMetrics(new org.springframework.beans.factory.ObjectProvider<>() {
            @Override public io.micrometer.core.instrument.MeterRegistry getObject(Object... args) { return registry; }
            @Override public io.micrometer.core.instrument.MeterRegistry getIfAvailable() { return registry; }
            @Override public io.micrometer.core.instrument.MeterRegistry getIfUnique() { return registry; }
            @Override public io.micrometer.core.instrument.MeterRegistry getObject() { return registry; }
        });
        HttpSloMetricsFilter filter = new HttpSloMetricsFilter(new org.springframework.beans.factory.ObjectProvider<>() {
            @Override public SloErrorBudgetMetrics getObject(Object... args) { return slo; }
            @Override public SloErrorBudgetMetrics getIfAvailable() { return slo; }
            @Override public SloErrorBudgetMetrics getIfUnique() { return slo; }
            @Override public SloErrorBudgetMetrics getObject() { return slo; }
        });

        // 200 OK & 429 rate-limited do NOT count as server availability failures
        for (int status : new int[]{200, 404, 429}) {
            MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/v1/projects");
            MockHttpServletResponse res = new MockHttpServletResponse();
            FilterChain chain = (r, s) -> ((MockHttpServletResponse) s).setStatus(status);
            filter.doFilter(req, res, chain);
        }

        // 500 counts toward API error budget
        MockHttpServletRequest errReq = new MockHttpServletRequest("GET", "/api/v1/projects");
        MockHttpServletResponse errRes = new MockHttpServletResponse();
        filter.doFilter(errReq, errRes, (r, s) -> ((MockHttpServletResponse) s).setStatus(500));

        SloDefinitions.ErrorBudgetSnapshot snap = slo.snapshot(SloErrorBudgetMetrics.API_AVAILABILITY_SLO);
        assertThat(snap.eligibleRequests()).isEqualTo(4);
        assertThat(snap.failedRequests()).isEqualTo(1);
        assertThat(snap.burnRatio()).isGreaterThan(1.0);
    }
}
