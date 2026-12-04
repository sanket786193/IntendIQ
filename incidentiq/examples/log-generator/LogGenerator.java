import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * IncidentIQ Demo Log Generator & Load Utility (Java 21 single-file source launcher).
 *
 * <p>Run directly with Java 21+:
 * <pre>
 *   set INCIDENTIQ_BASE_URL=http://localhost:8080
 *   set INCIDENTIQ_API_KEY=iiq_prod_...
 *   java LogGenerator.java --mode=batch --count=500 --batch-size=100 --concurrency=4
 * </pre>
 */
public class LogGenerator {

    private static final String SHARED_TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";
    private static final String DUPLICATE_EVENT_ID = "demo-idempotent-retry-0001";

    public static void main(String[] args) throws Exception {
        String baseUrl = envOrDefault("INCIDENTIQ_BASE_URL", "http://localhost:8080");
        String apiKey = System.getenv("INCIDENTIQ_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            System.err.println("ERROR: INCIDENTIQ_API_KEY environment variable must be set.");
            System.exit(1);
        }

        String mode = "batch";
        int totalEvents = 200;
        int batchSize = 50;
        int concurrency = 4;

        for (String arg : args) {
            if (arg.startsWith("--mode=")) {
                mode = arg.substring("--mode=".length()).toLowerCase();
            } else if (arg.startsWith("--count=")) {
                totalEvents = Integer.parseInt(arg.substring("--count=".length()));
            } else if (arg.startsWith("--batch-size=")) {
                batchSize = Math.min(500, Math.max(1, Integer.parseInt(arg.substring("--batch-size=".length()))));
            } else if (arg.startsWith("--concurrency=")) {
                concurrency = Math.max(1, Integer.parseInt(arg.substring("--concurrency=".length())));
            }
        }

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

        String runPrefix = UUID.randomUUID().toString().substring(0, 8);
        AtomicInteger successResponses = new AtomicInteger();
        AtomicInteger failedResponses = new AtomicInteger();

        long startNanos = System.nanoTime();
        try (ExecutorService pool = Executors.newFixedThreadPool(concurrency)) {
            List<Callable<Void>> tasks = new ArrayList<>();
            if ("phase5-demo".equals(mode)) {
                System.out.println("Running Phase 05 demo workflow: normal logs + error burst + idempotent duplicates...");
                // 1) Normal HTTP / payment events + shared trace
                for (int i = 0; i < 5; i++) {
                    String normal = buildEventJson(runPrefix, i % 2);
                    send(client, baseUrl + "/api/v1/logs/ingest", apiKey, normal, successResponses, failedResponses);
                }
                // 2) Burst of error events via batch
                StringBuilder burst = new StringBuilder("[");
                for (int i = 0; i < 20; i++) {
                    if (i > 0) burst.append(',');
                    burst.append(buildEventJson(runPrefix, 2 + (i % 3)));
                }
                burst.append(']');
                send(client, baseUrl + "/api/v1/logs/ingest/batch", apiKey,
                        "{\"batchId\":\"phase5-burst-" + runPrefix + "\",\"logs\":" + burst + "}",
                        successResponses, failedResponses);
                // 3) Submit identical duplicate event twice (only first produces outbox record)
                String dup = buildEventJson(runPrefix, 7);
                send(client, baseUrl + "/api/v1/logs/ingest", apiKey, dup, successResponses, failedResponses);
                send(client, baseUrl + "/api/v1/logs/ingest", apiKey, dup, successResponses, failedResponses);
            } else if ("phase6-demo".equals(mode)) {
                System.out.println("Running Phase 06 detection scenarios (DB errors, variable IDs, 15% HTTP error rate, >2000ms latency, FATAL)...");
                // Scenario A & B: 6 DB timeouts with distinct variable order IDs & UUIDs -> single grouped HIGH episode
                for (int i = 0; i < 6; i++) {
                    String msg = "Database timeout for order " + (10000 + i) + " ref=" + UUID.randomUUID();
                    String json = event("p6-db-" + runPrefix + "-" + i, "ERROR", msg,
                            SHARED_TRACE_ID, "00f067aa0ba902b7", "corr-p6-db-" + i,
                            "java.sql.SQLTimeoutException", "at OrderRepo.save(OrderRepo.java:88)",
                            "\"httpStatus\":500", Instant.now().toString());
                    send(client, baseUrl + "/api/v1/logs/ingest", apiKey, json, successResponses, failedResponses);
                }
                // Scenario C: 100 unique HTTP_REQUEST_COMPLETED requests with 15 HTTP 500 responses (15% > 10%)
                StringBuilder reqBatch = new StringBuilder("[");
                for (int i = 0; i < 100; i++) {
                    if (i > 0) reqBatch.append(',');
                    boolean err = i < 15;
                    reqBatch.append(event(
                            "p6-http-" + runPrefix + "-" + i,
                            err ? "ERROR" : "INFO",
                            err ? "HTTP 500 response on /api/checkout" : "HTTP 200 response on /api/checkout",
                            null, null, "corr-http-" + i, null, null,
                            "\"eventCategory\":\"HTTP_REQUEST_COMPLETED\",\"requestId\":\"req-" + runPrefix + "-" + i
                                    + "\",\"httpStatus\":" + (err ? 500 : 200) + ",\"durationMs\":45",
                            Instant.now().toString()
                    ));
                }
                reqBatch.append(']');
                send(client, baseUrl + "/api/v1/logs/ingest/batch", apiKey,
                        "{\"batchId\":\"p6-rate-" + runPrefix + "\",\"logs\":" + reqBatch + "}",
                        successResponses, failedResponses);
                // Scenario D: 12 slow completed HTTP requests (>2000ms)
                StringBuilder slowBatch = new StringBuilder("[");
                for (int i = 0; i < 12; i++) {
                    if (i > 0) slowBatch.append(',');
                    slowBatch.append(event(
                            "p6-slow-" + runPrefix + "-" + i,
                            "WARN",
                            "Slow HTTP request completed on /api/search",
                            null, null, "corr-slow-" + i, null, null,
                            "\"eventCategory\":\"HTTP_REQUEST_COMPLETED\",\"requestId\":\"slow-" + runPrefix + "-" + i
                                    + "\",\"httpStatus\":200,\"durationMs\":" + (2400 + i * 100),
                            Instant.now().toString()
                    ));
                }
                slowBatch.append(']');
                send(client, baseUrl + "/api/v1/logs/ingest/batch", apiKey,
                        "{\"batchId\":\"p6-slow-" + runPrefix + "\",\"logs\":" + slowBatch + "}",
                        successResponses, failedResponses);
                // Scenario E: 1 FATAL crash event -> immediate CRITICAL detection
                String fatalJson = event(
                        "p6-fatal-" + runPrefix, "FATAL", "JVM OutOfMemoryError in checkout worker",
                        null, null, "corr-fatal-" + runPrefix, "java.lang.OutOfMemoryError", null,
                        "\"heapUsedPct\":99", Instant.now().toString()
                );
                send(client, baseUrl + "/api/v1/logs/ingest", apiKey, fatalJson, successResponses, failedResponses);
            } else if ("single".equals(mode)) {
                for (int i = 0; i < totalEvents; i++) {
                    final int idx = i;
                    tasks.add(() -> {
                        String json = buildEventJson(runPrefix, idx);
                        send(client, baseUrl + "/api/v1/logs/ingest", apiKey, json, successResponses, failedResponses);
                        return null;
                    });
                }
            } else {
                int batchNum = 0;
                for (int offset = 0; offset < totalEvents; offset += batchSize) {
                    final int startIdx = offset;
                    final int endIdx = Math.min(totalEvents, offset + batchSize);
                    final String batchId = "gen-" + runPrefix + "-" + (++batchNum);
                    tasks.add(() -> {
                        StringBuilder logsArray = new StringBuilder("[");
                        for (int i = startIdx; i < endIdx; i++) {
                            if (i > startIdx) {
                                logsArray.append(',');
                            }
                            logsArray.append(buildEventJson(runPrefix, i));
                        }
                        logsArray.append(']');
                        String body = "{\"batchId\":\"" + batchId + "\",\"logs\":" + logsArray + "}";
                        send(client, baseUrl + "/api/v1/logs/ingest/batch", apiKey, body, successResponses, failedResponses);
                        return null;
                    });
                }
            }

            List<Future<Void>> futures = pool.invokeAll(tasks);
            for (Future<Void> future : futures) {
                future.get();
            }
        }

        double elapsedSec = (System.nanoTime() - startNanos) / 1_000_000_000.0;
        System.out.printf(
                "Completed mode=%s events=%d okRequests=%d failedRequests=%d duration=%.2fs throughput=%.1f events/sec%n",
                mode, totalEvents, successResponses.get(), failedResponses.get(), elapsedSec,
                elapsedSec > 0 ? totalEvents / elapsedSec : 0.0
        );
    }

    private static void send(
            HttpClient client,
            String url,
            String apiKey,
            String body,
            AtomicInteger ok,
            AtomicInteger failed
    ) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/json")
                    .header("X-IncidentIQ-API-Key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                ok.incrementAndGet();
            } else {
                failed.incrementAndGet();
                System.err.println("HTTP " + response.statusCode() + ": " + response.body());
            }
        } catch (Exception ex) {
            failed.incrementAndGet();
            System.err.println("Request error: " + ex.getMessage());
        }
    }

    private static String buildEventJson(String runPrefix, int index) {
        int scenario = index % 10;
        String now = Instant.now().toString();
        String eventId = (scenario == 7) ? DUPLICATE_EVENT_ID : ("gen-" + runPrefix + "-" + index);

        return switch (scenario) {
            case 0 -> event(eventId, "INFO", "GET /api/v1/orders completed in 18ms", null, null, null, null, null,
                    "\"httpMethod\":\"GET\",\"httpStatus\":200,\"latencyMs\":18", now);
            case 1 -> event(eventId, "INFO", "Payment captured successfully for order ORD-" + (10000 + index), null, null,
                    null, null, null, "\"paymentProvider\":\"stripe\",\"amountCents\":4999,\"currency\":\"USD\"", now);
            case 2 -> event(eventId, "ERROR", "PostgreSQL connection pool timeout waiting for HikariPool-1 after 3000ms",
                    SHARED_TRACE_ID, "00f067aa0ba902b7", "corr-checkout-" + (index / 10),
                    "java.sql.SQLTransientConnectionException",
                    "at com.incidentiq.demo.OrderRepo.save(OrderRepo.java:88)",
                    "\"poolActive\":20,\"poolMax\":20,\"timeoutMs\":3000", now);
            case 3 -> event(eventId, "ERROR", "HTTP 500 Internal Server Error on POST /api/v1/checkout",
                    SHARED_TRACE_ID, "11f067aa0ba902b8", "corr-checkout-" + (index / 10),
                    "org.springframework.web.client.HttpServerErrorException", null,
                    "\"httpStatus\":500,\"route\":\"/api/v1/checkout\"", now);
            case 4 -> event(eventId, "ERROR", "Unhandled NullPointerException evaluating shipping tax rule",
                    null, null, "corr-npe-" + index, "java.lang.NullPointerException",
                    "java.lang.NullPointerException: Cannot invoke TaxRule.rate()\\n\\tat TaxCalculator.compute(TaxCalculator.java:42)",
                    "\"region\":\"US-EAST\"", now);
            case 5 -> event(eventId, "WARN", "Slow downstream inventory check exceeded 850ms SLA threshold",
                    SHARED_TRACE_ID, "22f067aa0ba902b9", "corr-checkout-" + (index / 10), null, null,
                    "\"latencyMs\":1120,\"downstream\":\"inventory-service\"", now);
            case 6 -> event(eventId, "ERROR", "Repeated payment gateway circuit-breaker open for upstream stripe-eu",
                    null, null, "corr-cb-shared", "io.github.resilience4j.circuitbreaker.CallNotPermittedException",
                    null, "\"circuit\":\"stripe-eu\",\"failureRatePct\":74.5", now);
            case 7 -> event(eventId, "WARN", "Idempotent retry sample log event for deduplication testing",
                    null, null, "corr-idempotent-demo", null, null, "\"retryDemo\":true", now);
            case 8 -> event(eventId, "ERROR",
                    "Sanitization verification: password=demoSecret999 card=4111-1111-1111-1111 uri=postgres://svc:dbPass!@db:5432/app",
                    null, null, null, null, null,
                    "\"api_key\":\"demo-raw-secret\",\"token\":\"eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ0ZXN0In0.sigValue123456\"", now);
            default -> event(eventId, "INFO", "Distributed trace span finished for fulfillment workflow",
                    SHARED_TRACE_ID, "33f067aa0ba902ba", "corr-checkout-" + (index / 10), null, null,
                    "\"step\":\"dispatch\"", now);
        };
    }

    private static String event(
            String eventId,
            String level,
            String message,
            String traceId,
            String spanId,
            String correlationId,
            String exceptionType,
            String stackTrace,
            String extraAttributesJson,
            String occurredAt
    ) {
        StringBuilder sb = new StringBuilder(256);
        sb.append('{');
        sb.append("\"eventId\":\"").append(eventId).append("\",");
        sb.append("\"level\":\"").append(level).append("\",");
        sb.append("\"message\":\"").append(escape(message)).append("\",");
        if (traceId != null) {
            sb.append("\"traceId\":\"").append(traceId).append("\",");
        }
        if (spanId != null) {
            sb.append("\"spanId\":\"").append(spanId).append("\",");
        }
        if (correlationId != null) {
            sb.append("\"correlationId\":\"").append(correlationId).append("\",");
        }
        if (exceptionType != null) {
            sb.append("\"exceptionType\":\"").append(escape(exceptionType)).append("\",");
        }
        if (stackTrace != null) {
            sb.append("\"stackTrace\":\"").append(escape(stackTrace)).append("\",");
        }
        sb.append("\"serviceVersion\":\"1.0.0\",");
        sb.append("\"occurredAt\":\"").append(occurredAt).append("\",");
        sb.append("\"attributes\":{").append(extraAttributesJson).append('}');
        sb.append('}');
        return sb.toString();
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String envOrDefault(String key, String fallback) {
        String val = System.getenv(key);
        return (val == null || val.isBlank()) ? fallback : val.trim();
    }
}
