export interface DocTopic {
  slug: string;
  title: string;
  summary: string;
  badge: string;
  sections: Array<{
    heading: string;
    body: string[];
    bullets?: string[];
    code?: {
      language: string;
      caption: string;
      snippet: string;
    };
  }>;
}

export const INTEGRATION_SNIPPETS: Record<
  'Java & Spring Boot' | 'Go' | 'Python' | 'Node.js' | 'cURL',
  { single: string; batch: string }
> = {
  'Java & Spring Boot': {
    single: `// Spring Framework 6.1+ RestClient (Java 21)
var payload = Map.of(
    "eventId", UUID.randomUUID().toString(),
    "level", "ERROR",
    "message", "HikariPool-1 - Connection is not available, request timed out",
    "loggerName", "com.commerce.payment.CheckoutRepository",
    "traceId", MDC.get("traceId"),
    "exceptionType", "java.sql.SQLTransientConnectionException",
    "occurredAt", Instant.now().toString(),
    "attributes", Map.of("httpStatus", 500, "latencyMs", 30012)
);

var response = restClient.post()
    .uri("http://localhost:8080/api/v1/logs/ingest")
    .header("X-IncidentIQ-API-Key", System.getenv("INCIDENTIQ_INGEST_KEY"))
    .contentType(MediaType.APPLICATION_JSON)
    .body(payload)
    .retrieve()
    .toBodilessEntity();`,
    batch: `// Batch ingestion (POST /api/v1/logs/ingest/batch)
var batch = Map.of(
    "batchId", "batch-" + UUID.randomUUID(),
    "logs", List.of(
        Map.of(
            "eventId", UUID.randomUUID().toString(),
            "level", "INFO",
            "message", "Payment authorized in 44ms",
            "occurredAt", Instant.now().toString(),
            "attributes", Map.of("httpStatus", 200, "latencyMs", 44)
        ),
        Map.of(
            "eventId", UUID.randomUUID().toString(),
            "level", "ERROR",
            "message", "Stripe gateway returned HTTP 503",
            "exceptionType", "GatewayTimeoutException",
            "occurredAt", Instant.now().toString(),
            "attributes", Map.of("httpStatus", 503, "latencyMs", 5004)
        )
    )
);`,
  },
  Go: {
    single: `package main

import (
	"bytes"
	"encoding/json"
	"fmt"
	"net/http"
	"os"
	"time"
)

func sendLog() error {
	body, _ := json.Marshal(map[string]any{
		"eventId":       fmt.Sprintf("evt-%d", time.Now().UnixNano()),
		"level":         "ERROR",
		"message":       "Redis command timed out after 1500ms",
		"traceId":       "4bf92f3577b34da6a3ce929d0e0e4736",
		"exceptionType": "RedisTimeoutError",
		"occurredAt":    time.Now().UTC().Format(time.RFC3339Nano),
		"attributes":    map[string]any{"httpStatus": 500, "latencyMs": 1520},
	})
	req, err := http.NewRequest("POST", "http://localhost:8080/api/v1/logs/ingest", bytes.NewReader(body))
	if err != nil { return err }
	req.Header.Set("Content-Type", "application/json")
	req.Header.Set("X-IncidentIQ-API-Key", os.Getenv("INCIDENTIQ_INGEST_KEY"))
	res, err := (&http.Client{Timeout: 5 * time.Second}).Do(req)
	if err != nil { return err }
	defer res.Body.Close()
	if res.StatusCode >= 300 { return fmt.Errorf("ingest status %d", res.StatusCode) }
	return nil
}`,
    batch: `batchBody, _ := json.Marshal(map[string]any{
	"batchId": fmt.Sprintf("go-batch-%d", time.Now().UnixNano()),
	"logs": []map[string]any{
		{
			"eventId":    fmt.Sprintf("evt-1-%d", time.Now().UnixNano()),
			"level":      "INFO",
			"message":    "Inventory reserved for SKU-901",
			"occurredAt": time.Now().UTC().Format(time.RFC3339Nano),
			"attributes": map[string]any{"httpStatus": 200, "latencyMs": 18},
		},
	},
})
// POST to /api/v1/logs/ingest/batch with X-IncidentIQ-API-Key`,
  },
  Python: {
    single: `import datetime, os, uuid, requests

response = requests.post(
    "http://localhost:8080/api/v1/logs/ingest",
    headers={
        "Content-Type": "application/json",
        "X-IncidentIQ-API-Key": os.environ["INCIDENTIQ_INGEST_KEY"],
    },
    json={
        "eventId": str(uuid.uuid4()),
        "level": "ERROR",
        "message": "Order checkout failed while acquiring PostgreSQL lock",
        "traceId": "9a1f0b2c3d4e5f60718293a4b5c6d7e8",
        "exceptionType": "OperationalError",
        "occurredAt": datetime.datetime.now(datetime.timezone.utc).isoformat(),
        "attributes": {"httpStatus": 500, "latencyMs": 4210, "service": "order-service"},
    },
    timeout=5,
)
response.raise_for_status()`,
    batch: `batch_payload = {
    "batchId": f"py-batch-{uuid.uuid4()}",
    "logs": [
        {
            "eventId": str(uuid.uuid4()),
            "level": "INFO",
            "message": "Cart validation succeeded",
            "occurredAt": datetime.datetime.now(datetime.timezone.utc).isoformat(),
            "attributes": {"httpStatus": 200, "latencyMs": 22},
        },
        {
            "eventId": str(uuid.uuid4()),
            "level": "FATAL",
            "message": "Worker panic: unhandled OOM threshold",
            "exceptionType": "MemoryError",
            "occurredAt": datetime.datetime.now(datetime.timezone.utc).isoformat(),
        },
    ],
}
requests.post(
    "http://localhost:8080/api/v1/logs/ingest/batch",
    headers={"X-IncidentIQ-API-Key": os.environ["INCIDENTIQ_INGEST_KEY"]},
    json=batch_payload,
    timeout=5,
).raise_for_status()`,
  },
  'Node.js': {
    single: `const res = await fetch("http://localhost:8080/api/v1/logs/ingest", {
  method: "POST",
  headers: {
    "Content-Type": "application/json",
    "X-IncidentIQ-API-Key": process.env.INCIDENTIQ_INGEST_KEY ?? "",
  },
  body: JSON.stringify({
    eventId: crypto.randomUUID(),
    level: "ERROR",
    message: "Authentication token signing key rotation check failed",
    traceId: "tr-" + crypto.randomUUID(),
    exceptionType: "SignatureException",
    occurredAt: new Date().toISOString(),
    attributes: { httpStatus: 500, latencyMs: 310 },
  }),
});
if (!res.ok) throw new Error(\`IncidentIQ rejected log: \${res.status}\`);
const data = await res.json(); // { eventId, logId, status: "INGESTED" | "DUPLICATE", ingestedAt }`,
    batch: `const batchRes = await fetch("http://localhost:8080/api/v1/logs/ingest/batch", {
  method: "POST",
  headers: {
    "Content-Type": "application/json",
    "X-IncidentIQ-API-Key": process.env.INCIDENTIQ_INGEST_KEY ?? "",
  },
  body: JSON.stringify({
    batchId: "node-" + crypto.randomUUID(),
    logs: [
      {
        eventId: crypto.randomUUID(),
        level: "WARN",
        message: "Upstream gateway latency 920ms exceeded target budget",
        occurredAt: new Date().toISOString(),
        attributes: { httpStatus: 200, latencyMs: 920 },
      },
    ],
  }),
});`,
  },
  cURL: {
    single: `curl -fsS -X POST "http://localhost:8080/api/v1/logs/ingest" \\
  -H "Content-Type: application/json" \\
  -H "X-IncidentIQ-API-Key: \${INCIDENTIQ_INGEST_KEY}" \\
  -d '{
    "eventId": "evt-curl-001",
    "level": "ERROR",
    "message": "Payment gateway timeout after 30000ms",
    "traceId": "trace-pay-001",
    "exceptionType": "SocketTimeoutException",
    "occurredAt": "2026-12-15T10:00:00Z",
    "attributes": { "httpStatus": 504, "latencyMs": 30002 }
  }'`,
    batch: `curl -fsS -X POST "http://localhost:8080/api/v1/logs/ingest/batch" \\
  -H "Content-Type: application/json" \\
  -H "X-IncidentIQ-API-Key: \${INCIDENTIQ_INGEST_KEY}" \\
  -d '{
    "batchId": "batch-curl-001",
    "logs": [
      {
        "eventId": "evt-batch-1",
        "level": "ERROR",
        "message": "HikariPool-1 connection request timed out",
        "occurredAt": "2026-12-15T10:00:01Z",
        "attributes": { "httpStatus": 500, "latencyMs": 30010 }
      }
    ]
  }'`,
  },
};

export const DOC_TOPICS: DocTopic[] = [
  {
    slug: 'getting-started',
    title: 'Getting Started & Local Installation',
    summary: 'Prerequisites, Docker Compose stack startup, RSA key generation, and environment setup.',
    badge: 'Quickstart',
    sections: [
      {
        heading: 'Prerequisites & Environment Setup',
        body: [
          'IncidentIQ requires Java 21, Docker Desktop / Engine with Compose v2, and Node.js 22 (for local frontend dev). Copy .env.example to .env and generate RS256 JWT signing keys before booting the backend.',
        ],
        bullets: [
          'PostgreSQL 16 (pgvector/pgvector:pg16) automatically runs Flyway V1–V11 migrations on backend startup.',
          'Apache Kafka 3.8 runs in KRaft mode (no ZooKeeper required) on localhost:9092.',
          'Redis 7.4 powers distributed Cache-Aside, Lua token-bucket rate limits, and SSE fan-out when INCIDENTIQ_REDIS_ENABLED=true.',
        ],
        code: {
          language: 'bash',
          caption: 'Local startup sequence',
          snippet: `cp .env.example .env
mkdir -p keys
openssl genpkey -algorithm RSA -out keys/private.pem -pkeyopt rsa_keygen_bits:2048
openssl rsa -pubout -in keys/private.pem -out keys/public.pem
docker compose up -d postgres kafka redis
./mvnw spring-boot:run`,
        },
      },
      {
        heading: 'Troubleshooting Common Setup Issues',
        body: [
          'If startup fails immediately in prod profile, inspect ProductionConfigurationValidator output—it enforces explicit RSA keys, >=32-char SERVICE_CREDENTIAL_HMAC_SECRET, non-default Redis credentials, and non-wildcard CORS origins.',
        ],
        bullets: [
          'HTTP 413 on knowledge uploads: spring.servlet.multipart.max-file-size=10MB (matches RagProperties max-upload-bytes=10485760).',
          'Demo endpoint 404/403: set INCIDENTIQ_DEMO_ENABLED=true explicitly in dev/local .env (disabled by default in prod).',
        ],
      },
    ],
  },
  {
    slug: 'authentication',
    title: 'Authentication, JWT Rotation & RBAC',
    summary: 'Dual security chains, Argon2id credentials, refresh reuse revocation, and project RBAC.',
    badge: 'Security',
    sections: [
      {
        heading: 'Human JWT vs Machine Ingestion Chains',
        body: [
          'SecurityConfig configures two strictly ordered stateless SecurityFilterChains: @Order(1) matches /api/v1/logs/ingest/** using X-IncidentIQ-API-Key, while @Order(2) secures management and query APIs with RS256 Bearer JWTs.',
        ],
        bullets: [
          'Access tokens expire in 15m (JWT_ACCESS_TOKEN_EXPIRATION); refresh rotation locks rows via SELECT FOR UPDATE and revokes entire families on reuse.',
          'Passwords use Argon2id (DelegatingPasswordEncoder) and LoginService equalizes timing for nonexistent emails.',
          'Project permissions separate OWNER, MAINTAINER, RESPONDER, and VIEWER across every endpoint.',
        ],
      },
      {
        heading: 'Service Credential Format',
        body: [
          'Service credentials are returned in plaintext once upon creation or rotation (iiq_<env>_<keyId>.<secret>) and stored as salted HMAC-SHA256 hashes.',
        ],
      },
    ],
  },
  {
    slug: 'log-ingestion',
    title: 'Structured Log Ingestion & SDK Examples',
    summary: 'Endpoint contracts, secret scrubbing, idempotency, batch ingestion, and multi-language examples.',
    badge: 'Ingestion',
    sections: [
      {
        heading: 'Ingestion Endpoints & Guarantees',
        body: [
          'Services post single events to POST /api/v1/logs/ingest or batches up to 500 events (2 MB payload limit) to POST /api/v1/logs/ingest/batch. Environment and project ownership come strictly from the authenticated API key—client payloads cannot spoof project or service IDs.',
        ],
        bullets: [
          'Accepted events normalize levels (TRACE, DEBUG, INFO, WARN, ERROR, FATAL), scrub secrets/tokens, and deduplicate by (service_id, event_id).',
          'Both log_events and outbox_events commit in a single ACID database transaction.',
          'Duplicate eventId submissions return 200 OK with status="DUPLICATE" instead of creating duplicate incidents.',
        ],
      },
    ],
  },
  {
    slug: 'detection-rules',
    title: 'Detection Rules & Sliding Windows',
    summary: 'Rule types, grouping keys, episode deduplication, recovery tracking, and dry-run simulation.',
    badge: 'Detection',
    sections: [
      {
        heading: 'Supported Detection Strategies',
        body: [
          'Detection consumers evaluate normalized Kafka log events against persisted project rules and sliding observation windows in PostgreSQL.',
        ],
        bullets: [
          'ERROR_COUNT: triggers when matching ERROR/FATAL count reaches threshold within windowSeconds.',
          'ERROR_RATE: triggers when error percentage (HTTP >=500 or error logs) exceeds thresholdPercent once minimumSamples is met.',
          'LATENCY_THRESHOLD: triggers when attributes.latencyMs violations meet minimumViolations inside the window.',
          'CRITICAL_EVENT: triggers immediately on critical FATAL logs/exception patterns.',
        ],
        code: {
          language: 'json',
          caption: 'POST /api/v1/projects/{projectId}/detection-rules',
          snippet: `{
  "name": "Payment DB Pool Exhaustion",
  "type": "ERROR_COUNT",
  "environment": "PRODUCTION",
  "groupBy": "ERROR_FINGERPRINT",
  "windowSeconds": 60,
  "threshold": 3,
  "minimumSamples": 3,
  "cooldownSeconds": 300,
  "severity": "CRITICAL",
  "conditions": {
    "levels": ["ERROR", "FATAL"],
    "exceptionTypes": ["SQLTransientConnectionException"]
  }
}`,
        },
      },
    ],
  },
  {
    slug: 'incidents',
    title: 'Incident Lifecycle & Optimistic Concurrency',
    summary: 'Valid transitions, response cycle timestamps (MTTA/MTTR), evidence links, and postmortems.',
    badge: 'Workflow',
    sections: [
      {
        heading: 'State Machine & Optimistic Locking',
        body: [
          'IncidentTransitionPolicy governs lifecycle mutations: OPEN -> ACKNOWLEDGED -> INVESTIGATING -> MITIGATED -> RESOLVED (plus REOPEN to INVESTIGATING and MERGED terminal state). Every mutation validates expectedVersion to prevent silent lost updates (returning 409 Conflict).',
        ],
        bullets: [
          'Responder assignments, notes, redacted comments, log/custom evidence, RELATED_TO/DUPLICATE_OF links, and postmortems record immutable entries in incident_timeline.',
        ],
      },
    ],
  },
  {
    slug: 'ai-investigations',
    title: 'AI Root Cause Analysis & Provider Safety',
    summary: 'Lease-backed worker jobs, prompt injection sanitization, tool bounds, and 9-stage citation checks.',
    badge: 'AI RCA',
    sections: [
      {
        heading: 'Three-Phase Durable Execution & Guardrails',
        body: [
          'InvestigationExecutionService never calls an LLM inside a database transaction: Phase B claims a timed lease, the external phase builds a secret-scrubbed bounded context and invokes OpenAI/Ollama/Test adapters, and Phase C validates citations before committing.',
        ],
        bullets: [
          'ContextSanitizer strips Bearer tokens, AWS keys, passwords, and connection strings prior to prompting.',
          'IncidentInvestigationTools permits read-only project-scoped lookups capped by INCIDENTIQ_AI_MAX_TOOL_CALLS.',
          'AiResponseValidator rejects any hypothesis citing nonexistent evidence or runbook chunk IDs.',
        ],
      },
    ],
  },
  {
    slug: 'knowledge-base',
    title: 'RAG Knowledge Base & Hybrid Search',
    summary: 'Heading-aware chunking, pgvector cosine similarity, GIN tsvector FTS, and Reciprocal Rank Fusion.',
    badge: 'RAG',
    sections: [
      {
        heading: 'Ingestion, Chunking & RRF Scoring',
        body: [
          'Uploaded Markdown, text, and PDF runbooks (<=10 MB) are parsed safely, split by HeadingAwareChunker (~500 target tokens, 75-token overlap), embedded in pgvector, and indexed into PostgreSQL tsvector columns.',
        ],
        bullets: [
          'Hybrid queries combine vector similarity and FTS matches using Reciprocal Rank Fusion (k=60).',
          'Every SQL predicate enforces project_id = :projectId AND deleted_at IS NULL AND active_version_id = c.document_version_id.',
          'When embedding providers are unavailable offline, search degrades cleanly to keyword FTS instead of failing requests.',
        ],
      },
    ],
  },
  {
    slug: 'api',
    title: 'REST API Conventions & OpenAPI Reference',
    summary: 'Authentication headers, pagination contracts, RFC 9457 Problem Details, and rate limits.',
    badge: 'API v1',
    sections: [
      {
        heading: 'Standard Headers & Response Contracts',
        body: [
          'OpenAPI 3.1 specifications are maintained in docs/api/openapi.json (generated via OpenApiSpecExportTest). Interactive Swagger UI (/swagger-ui.html) is enabled in dev and explicitly disabled in prod.',
        ],
        bullets: [
          'Errors follow RFC 9457 ProblemDetail with correlationId, timestamp, and validation errors map.',
          '409 Conflict indicates optimistic version mismatch; 429 & 503 return Retry-After seconds.',
          'SSE streams (/api/v1/projects/{projectId}/events/stream) authenticate strictly via Authorization: Bearer headers (no query token leakage).',
        ],
      },
    ],
  },
  {
    slug: 'architecture',
    title: 'Modular Monolith Architecture & Operations',
    summary: '13 bounded packages, ArchUnit enforcement, Kafka outbox reliability, and production Compose topology.',
    badge: 'Architecture',
    sections: [
      {
        heading: 'Hexagonal Boundaries & Reliability Patterns',
        body: [
          'ArchitectureFitnessTest executes 35 ArchUnit rules proving domain packages never import Spring/JPA/Kafka/Jackson and feature modules communicate exclusively through public application ports.',
        ],
        bullets: [
          'Transactional Outbox (FOR UPDATE SKIP LOCKED + claimToken leases) -> Kafka (acks=all) -> consumer_receipts deduplication -> .DLT replay API.',
          'Nginx terminates TLS, blocks /actuator/prometheus & /swagger-ui in prod, and disables proxy_buffering for SSE.',
          'Prometheus, Grafana dashboards, Alertmanager rules, Tempo, and OpenTelemetry Collector ship under infra/.',
        ],
      },
    ],
  },
];
