export type DemoScenarioKey =
  | 'DB_EXHAUSTION'
  | 'PAYMENT_HTTP_500'
  | 'REDIS_UNAVAILABILITY'
  | 'CRITICAL_FATAL_FAILURE';

export interface DemoServiceItem {
  id: string;
  name: string;
  slug: string;
  environment: string;
  technologyStack: string;
  status: string;
  logCount: number;
  errorCount: number;
}

export interface DemoLogItem {
  id: string;
  eventId: string;
  serviceId: string;
  serviceName: string;
  environment: string;
  level: 'INFO' | 'WARN' | 'ERROR' | 'FATAL';
  message: string;
  exceptionType?: string | null;
  traceId: string;
  occurredAt: string;
  attributes: Record<string, unknown>;
}

export interface DemoRuleItem {
  id: string;
  name: string;
  ruleType: string;
  severity: string;
  windowSeconds: number;
  expression: string;
  status: string;
}

export interface DemoHypothesisItem {
  hypothesisId: string;
  title: string;
  description: string;
  confidence: 'HIGH' | 'MEDIUM' | 'LOW';
  evidenceIds: string[];
  knowledgeCitations: string[];
  verificationSteps: string[];
}

export interface DemoAnalysisItem {
  analysisId: string;
  mode: string;
  summary: string;
  hypotheses: DemoHypothesisItem[];
  missingEvidence: string[];
  limitations: string[];
  completedAt: string;
}

export interface DemoIncidentItem {
  id: string;
  reference: string;
  serviceId: string;
  serviceName: string;
  title: string;
  severity: 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
  status: 'OPEN' | 'ACKNOWLEDGED' | 'INVESTIGATING' | 'MITIGATED' | 'RESOLVED';
  source: string;
  fingerprint: string;
  createdAt: string;
  acknowledgedAt?: string | null;
  resolvedAt?: string | null;
  resolutionSummary?: string | null;
  timeline: string[];
  analysis?: DemoAnalysisItem | null;
}

export interface DemoKnowledgeItem {
  id: string;
  title: string;
  documentType: string;
  category: string;
  excerpt: string;
  relevanceScore: number;
}

export interface DemoNotificationItem {
  id: string;
  eventType: string;
  severity: string;
  title: string;
  summary: string;
  incidentId?: string | null;
  externalDeliverySuppressed: boolean;
  read: boolean;
  createdAt: string;
}

export interface DemoPipelineStep {
  stage: string;
  detail: string;
  timestamp: string;
}

export interface DemoSessionSnapshot {
  sessionId: string;
  projectName: string;
  tenantTag: string;
  mode: string;
  createdAt: string;
  expiresAt: string;
  services: DemoServiceItem[];
  logs: DemoLogItem[];
  rules: DemoRuleItem[];
  incidents: DemoIncidentItem[];
  knowledgeDocs: DemoKnowledgeItem[];
  notifications: DemoNotificationItem[];
  lastSimulationTrace: DemoPipelineStep[];
  quota: {
    simulationsUsed: number;
    maxSimulations: number;
    aiAnalysesUsed: number;
    maxAiAnalyses: number;
  };
}

export const DEMO_SCENARIOS: Array<{
  key: DemoScenarioKey;
  label: string;
  service: string;
  severity: 'HIGH' | 'CRITICAL';
  summary: string;
}> = [
  {
    key: 'DB_EXHAUSTION',
    label: 'Scenario A: DB Connection Exhaustion',
    service: 'Payment Service',
    severity: 'CRITICAL',
    summary: 'Simulates HikariPool-1 timeout, SQLTransientConnectionException & 30s checkout latency.',
  },
  {
    key: 'PAYMENT_HTTP_500',
    label: 'Scenario B: Payment Gateway 5xx',
    service: 'Order Service',
    severity: 'HIGH',
    summary: 'Simulates HTTP 502/500 gateway failures breaching 20% sliding-window error rate.',
  },
  {
    key: 'REDIS_UNAVAILABILITY',
    label: 'Scenario C: Redis Cache Timeout',
    service: 'Inventory Service',
    severity: 'HIGH',
    summary: 'Simulates Redis command timeouts > 1500ms causing PostgreSQL fallback latency spike.',
  },
  {
    key: 'CRITICAL_FATAL_FAILURE',
    label: 'Scenario D: Critical FATAL Trap',
    service: 'Authentication Service',
    severity: 'CRITICAL',
    summary: 'Simulates FATAL JWKS RS256 signing failure triggering immediate critical detection.',
  },
];

export const WALKTHROUGH_STEPS = [
  { id: 1, tab: 'overview', title: 'Explore Operational Dashboard', detail: 'Inspect synthetic Commerce Platform service KPIs, error counts, and isolated tenant quota limits.' },
  { id: 2, tab: 'overview', title: 'Review Registered Services', detail: 'Five isolated Commerce Platform microservices ship telemetry via project-scoped API keys.' },
  { id: 3, tab: 'logs', title: 'Inspect Application Logs', detail: 'Search sanitized structured logs, trace IDs, HTTP status attributes, and latencies.' },
  { id: 4, tab: 'overview', title: 'Simulate a Production Failure', detail: 'Trigger Scenario A–D above to push a rate-limited burst of synthetic failures.' },
  { id: 5, tab: 'rules', title: 'Observe Automatic Detection', detail: 'Verify which sliding-window rule matched and inspect the 7-stage ingestion-to-incident pipeline trace.' },
  { id: 6, tab: 'incidents', title: 'Open Incident Workspace', detail: 'Select an OPEN synthetic incident, review timeline entries, and acknowledge ownership.' },
  { id: 7, tab: 'incidents', title: 'Run Deterministic AI Investigation', detail: 'Trigger bounded RCA (explicitly labeled Deterministic Demo Mode under session AI quota).' },
  { id: 8, tab: 'incidents', title: 'Verify Supporting Evidence', detail: 'Cross-check evidence citations [E1], [E2] against actual synthetic trace IDs.' },
  { id: 9, tab: 'knowledge', title: 'Search Historical Knowledge', detail: 'Query indexed Commerce Platform runbooks and past postmortems via hybrid RRF demo search.' },
  { id: 10, tab: 'incidents', title: 'Resolve Demo Incident', detail: 'Complete incident remediation and record resolution notes to update lifecycle timestamps.' },
  { id: 11, tab: 'overview', title: 'Verify Updated Metrics', detail: 'Return to Overview & Analytics to verify active vs resolved counters and notifications updated.' },
] as const;

export function createBrowserSandboxSnapshot(): DemoSessionSnapshot {
  const now = new Date();
  const iso = (offsetSec = 0) => new Date(now.getTime() + offsetSec * 1000).toISOString();
  const sid = crypto.randomUUID ? crypto.randomUUID() : '11111111-1111-4111-8111-111111111111';

  const services: DemoServiceItem[] = [
    { id: 'svc-pay', name: 'Payment Service', slug: 'payment-service', environment: 'PRODUCTION', technologyStack: 'Java 21 / Spring Boot / PostgreSQL', status: 'ACTIVE', logCount: 1840, errorCount: 2 },
    { id: 'svc-ord', name: 'Order Service', slug: 'order-service', environment: 'PRODUCTION', technologyStack: 'Java 21 / Spring Boot / Kafka', status: 'ACTIVE', logCount: 2410, errorCount: 1 },
    { id: 'svc-inv', name: 'Inventory Service', slug: 'inventory-service', environment: 'PRODUCTION', technologyStack: 'Java 21 / Spring Boot / Redis', status: 'ACTIVE', logCount: 1320, errorCount: 0 },
    { id: 'svc-auth', name: 'Authentication Service', slug: 'authentication-service', environment: 'PRODUCTION', technologyStack: 'Java 21 / Spring Security / RS256', status: 'ACTIVE', logCount: 980, errorCount: 0 },
    { id: 'svc-notif', name: 'Notification Service', slug: 'notification-service', environment: 'PRODUCTION', technologyStack: 'Java 21 / SMTP / Webhook', status: 'ACTIVE', logCount: 615, errorCount: 0 },
  ];

  const histId = 'inc-demo-0001';

  return {
    sessionId: sid,
    projectName: 'Commerce Platform',
    tenantTag: `demo_${sid.slice(0, 8)}`,
    mode: 'DETERMINISTIC_BROWSER_SANDBOX',
    createdAt: iso(0),
    expiresAt: iso(1800),
    services,
    logs: [
      {
        id: 'log-1',
        eventId: 'demo-seed-1',
        serviceId: 'svc-pay',
        serviceName: 'Payment Service',
        environment: 'PRODUCTION',
        level: 'INFO',
        message: 'Payment settled via stripe gateway in 64ms',
        traceId: 'tr-seed-101',
        occurredAt: iso(-120),
        attributes: { httpStatus: 200, latencyMs: 64, syntheticDemo: true },
      },
      {
        id: 'log-2',
        eventId: 'demo-seed-2',
        serviceId: 'svc-ord',
        serviceName: 'Order Service',
        environment: 'PRODUCTION',
        level: 'INFO',
        message: 'Checkout order ORD-88412 published to Kafka outbox',
        traceId: 'tr-seed-102',
        occurredAt: iso(-95),
        attributes: { httpStatus: 200, latencyMs: 38, syntheticDemo: true },
      },
      {
        id: 'log-3',
        eventId: 'demo-seed-3',
        serviceId: 'svc-inv',
        serviceName: 'Inventory Service',
        environment: 'PRODUCTION',
        level: 'WARN',
        message: 'Redis cache lookup slow (410ms) for SKU-901',
        traceId: 'tr-seed-103',
        occurredAt: iso(-60),
        attributes: { httpStatus: 200, latencyMs: 410, syntheticDemo: true },
      },
      {
        id: 'log-4',
        eventId: 'demo-seed-4',
        serviceId: 'svc-auth',
        serviceName: 'Authentication Service',
        environment: 'PRODUCTION',
        level: 'INFO',
        message: 'Issued RS256 access token pair for customer session',
        traceId: 'tr-seed-104',
        occurredAt: iso(-30),
        attributes: { httpStatus: 200, latencyMs: 19, syntheticDemo: true },
      },
    ],
    rules: [
      { id: 'rule-1', name: 'DB Connection Exhaustion', ruleType: 'ERROR_COUNT', severity: 'CRITICAL', windowSeconds: 60, expression: 'ERROR/FATAL >= 3', status: 'ACTIVE' },
      { id: 'rule-2', name: 'Checkout HTTP Error Rate', ruleType: 'ERROR_RATE', severity: 'HIGH', windowSeconds: 60, expression: '5xx Rate > 20%', status: 'ACTIVE' },
      { id: 'rule-3', name: 'Cache & API Latency Spike', ruleType: 'LATENCY_THRESHOLD', severity: 'HIGH', windowSeconds: 60, expression: 'p99 Latency > 1000ms', status: 'ACTIVE' },
      { id: 'rule-4', name: 'Critical FATAL Trap', ruleType: 'CRITICAL_EVENT', severity: 'CRITICAL', windowSeconds: 60, expression: 'FATAL event match', status: 'ACTIVE' },
    ],
    incidents: [
      {
        id: histId,
        reference: 'DEMO-0001',
        serviceId: 'svc-pay',
        serviceName: 'Payment Service',
        title: '[Synthetic] Historical HikariPool-1 timeout during flash checkout',
        severity: 'HIGH',
        status: 'RESOLVED',
        source: 'DETECTION',
        fingerprint: 'hist-hikari-001',
        createdAt: iso(-7200),
        acknowledgedAt: iso(-7020),
        resolvedAt: iso(-6300),
        resolutionSummary: 'Terminated idle PostgreSQL reporting session and tuned HikariCP max lifetime.',
        timeline: [
          `${iso(-7200)} • INCIDENT_CREATED — Baseline resolved incident for RAG historical grounding`,
          `${iso(-6300)} • STATUS_RESOLVED — Verified HikariCP pool recovery`,
        ],
        analysis: null,
      },
    ],
    knowledgeDocs: [
      {
        id: 'kb-1',
        title: 'PostgreSQL HikariPool Connection Exhaustion Runbook (Synthetic)',
        documentType: 'RUNBOOK',
        category: 'DATABASE',
        excerpt: 'Inspect pg_stat_activity for idle-in-transaction sessions and compare HikariCP active vs maxPoolSize before terminating blocking queries.',
        relevanceScore: 0.96,
      },
      {
        id: 'kb-2',
        title: 'Postmortem: Redis Cluster Timeout & Cache-Aside Fallback (Synthetic)',
        documentType: 'POSTMORTEM',
        category: 'CACHE',
        excerpt: 'When Redis latency exceeds 1500ms, verify circuit breaker threshold and monitor PostgreSQL read pool fallback saturation.',
        relevanceScore: 0.89,
      },
      {
        id: 'kb-3',
        title: 'RS256 Signing & Payment Gateway 5xx Failover Guide (Synthetic)',
        documentType: 'RUNBOOK',
        category: 'SECURITY',
        excerpt: 'Inspect JWT key mounting permissions under /app/keys and upstream Stripe/payment gateway circuit breaker metrics.',
        relevanceScore: 0.84,
      },
    ],
    notifications: [
      {
        id: 'notif-seed-1',
        eventType: 'INCIDENT_RESOLVED',
        severity: 'HIGH',
        title: 'Baseline incident DEMO-0001 resolved',
        summary: 'Synthetic historical incident available for RAG retrieval verification.',
        incidentId: histId,
        externalDeliverySuppressed: true,
        read: true,
        createdAt: iso(-6300),
      },
    ],
    lastSimulationTrace: [
      {
        stage: '0. Sandbox Ready',
        detail: `Isolated Commerce Platform tenant initialized (external alerts disabled)`,
        timestamp: iso(0),
      },
    ],
    quota: {
      simulationsUsed: 0,
      maxSimulations: 12,
      aiAnalysesUsed: 0,
      maxAiAnalyses: 5,
    },
  };
}

export function simulateInBrowserSandbox(
  current: DemoSessionSnapshot,
  scenario: DemoScenarioKey,
): DemoSessionSnapshot {
  if (current.quota.simulationsUsed >= current.quota.maxSimulations) {
    throw new Error(`Demo simulation quota reached (${current.quota.maxSimulations} max per session).`);
  }
  const spec = DEMO_SCENARIOS.find((s) => s.key === scenario)!;
  const svc = current.services.find((s) => s.name === spec.service) ?? current.services[0];
  const now = new Date();
  const tag = Date.now().toString(36);
  const burst = scenario === 'CRITICAL_FATAL_FAILURE' ? 3 : 5;

  const scenarioMessages: Record<DemoScenarioKey, { msg: string; exc: string; http: number; ms: number; expr: string }> = {
    DB_EXHAUSTION: {
      msg: 'HikariPool-1 - Connection is not available, request timed out after 30000ms',
      exc: 'java.sql.SQLTransientConnectionException',
      http: 500,
      ms: 30012,
      expr: 'ERROR_COUNT >= 3 in 60s',
    },
    PAYMENT_HTTP_500: {
      msg: 'Upstream payment settlement gateway returned HTTP 502/500 across checkout batch',
      exc: 'com.commerce.payment.GatewayTimeoutException',
      http: 502,
      ms: 4820,
      expr: 'ERROR_RATE > 20% in 60s',
    },
    REDIS_UNAVAILABILITY: {
      msg: 'Redis command timed out after 1500ms; falling back to primary PostgreSQL inventory lookup',
      exc: 'io.lettuce.core.RedisCommandTimeoutException',
      http: 500,
      ms: 1540,
      expr: 'LATENCY_THRESHOLD > 1000ms',
    },
    CRITICAL_FATAL_FAILURE: {
      msg: 'FATAL JWKS RSA signing key rotation verification failed; token issuance halted',
      exc: 'java.security.SignatureException',
      http: 500,
      ms: 920,
      expr: 'CRITICAL_EVENT == FATAL',
    },
  };
  const cfg = scenarioMessages[scenario];
  const newLogs: DemoLogItem[] = Array.from({ length: burst }, (_, i) => ({
    id: `log-${tag}-${i + 1}`,
    eventId: `demo-${tag}-${i + 1}`,
    serviceId: svc.id,
    serviceName: svc.name,
    environment: 'PRODUCTION',
    level:
      scenario === 'CRITICAL_FATAL_FAILURE' || (scenario === 'DB_EXHAUSTION' && i === burst - 1)
        ? 'FATAL'
        : 'ERROR',
    message: cfg.msg,
    exceptionType: cfg.exc,
    traceId: `tr-demo-${tag}-${i + 1}`,
    occurredAt: new Date(now.getTime() - (burst - 1 - i) * 1000).toISOString(),
    attributes: { httpStatus: cfg.http, latencyMs: cfg.ms, syntheticDemo: true },
  }));

  const ref = `DEMO-${String(current.incidents.length + 1).padStart(4, '0')}`;
  const incId = `inc-${tag}`;
  const fp = `${svc.slug}-${scenario.toLowerCase().slice(0, 8)}`;
  const nowIso = now.toISOString();

  const newIncident: DemoIncidentItem = {
    id: incId,
    reference: ref,
    serviceId: svc.id,
    serviceName: svc.name,
    title: `[Synthetic] ${spec.label.replace(/^Scenario [A-D]: /, '')}`,
    severity: spec.severity,
    status: 'OPEN',
    source: 'DETECTION',
    fingerprint: fp,
    createdAt: nowIso,
    timeline: [
      `${nowIso} • INCIDENT_CREATED — Automatic detection rule matched (${cfg.expr})`,
      `${nowIso} • EVIDENCE_LINKED — Linked ${burst} synthetic log events (fingerprint=${fp})`,
    ],
    analysis: null,
  };

  return {
    ...current,
    services: current.services.map((s) =>
      s.id === svc.id ? { ...s, logCount: s.logCount + burst, errorCount: s.errorCount + burst } : s,
    ),
    logs: [...newLogs, ...current.logs].slice(0, 80),
    incidents: [newIncident, ...current.incidents],
    notifications: [
      {
        id: `notif-${tag}`,
        eventType: 'INCIDENT_CREATED',
        severity: spec.severity,
        title: `New ${spec.severity} demo incident ${ref}`,
        summary: `${svc.name}: ${spec.summary} (external alerts suppressed)`,
        incidentId: incId,
        externalDeliverySuppressed: true,
        read: false,
        createdAt: nowIso,
      },
      ...current.notifications,
    ],
    lastSimulationTrace: [
      { stage: '1. Synthetic Log Generator', detail: `Generated ${burst} structured events for ${svc.name}`, timestamp: nowIso },
      { stage: '2. API-Key Auth & Normalization', detail: 'Validated demo session scope; scrubbed secrets & normalized levels', timestamp: nowIso },
      { stage: '3. Outbox Persistence (Demo TX)', detail: `Committed logs + event envelope (${current.tenantTag})`, timestamp: nowIso },
      { stage: '4. Kafka Partition Dispatch', detail: `Published LOG_INGESTED keyed by ${svc.slug}`, timestamp: nowIso },
      { stage: '5. Sliding-Window Evaluation', detail: `Rule matched: ${cfg.expr} (fingerprint=${fp})`, timestamp: nowIso },
      { stage: `6. Incident Created (${ref})`, detail: `Opened ${spec.severity} incident without duplicate side effects`, timestamp: nowIso },
      { stage: '7. Safe In-App Notification', detail: 'Created demo inbox entry; external SMTP/Slack suppressed', timestamp: nowIso },
    ],
    quota: {
      ...current.quota,
      simulationsUsed: current.quota.simulationsUsed + 1,
    },
  };
}

export function analyzeInBrowserSandbox(
  current: DemoSessionSnapshot,
  incidentId: string,
): DemoSessionSnapshot {
  if (current.quota.aiAnalysesUsed >= current.quota.maxAiAnalyses) {
    throw new Error(`Demo AI quota reached (${current.quota.maxAiAnalyses} analyses max per session).`);
  }
  const inc = current.incidents.find((i) => i.id === incidentId);
  if (!inc) throw new Error('Incident not found in demo session.');
  const nowIso = new Date().toISOString();
  const topDoc = current.knowledgeDocs[0];

  const report: DemoAnalysisItem = {
    analysisId: `ana-${Date.now().toString(36)}`,
    mode: 'DETERMINISTIC_BROWSER_SANDBOX',
    summary: `Deterministic demonstration RCA (not live OpenAI/Ollama output) for ${inc.reference}: Correlated ${inc.serviceName} failure telemetry against Commerce Platform runbook patterns.`,
    hypotheses: [
      {
        hypothesisId: 'H1',
        title: `Resource saturation or dependency timeout on ${inc.serviceName}`,
        description: `Synthetic ERROR/FATAL logs match fingerprint ${inc.fingerprint} and align with verified remediation steps in ${topDoc.title}.`,
        confidence: 'HIGH',
        evidenceIds: ['E1', 'E2'],
        knowledgeCitations: [topDoc.title],
        verificationSteps: [
          `Check active connection pool and latency percentiles for ${inc.serviceName}`,
          'Verify circuit breaker state and fallback load before scaling pods',
        ],
      },
    ],
    missingEvidence: ['Live OpenAI/Ollama inference omitted in browser deterministic sandbox mode'],
    limitations: ['Simulated telemetry only; generated deterministically within demo AI quota'],
    completedAt: nowIso,
  };

  return {
    ...current,
    incidents: current.incidents.map((item) =>
      item.id === incidentId
        ? {
            ...item,
            timeline: [...item.timeline, `${nowIso} • ANALYSIS_COMPLETED — Deterministic demo RCA generated`],
            analysis: report,
          }
        : item,
    ),
    quota: {
      ...current.quota,
      aiAnalysesUsed: current.quota.aiAnalysesUsed + 1,
    },
  };
}

export function transitionInBrowserSandbox(
  current: DemoSessionSnapshot,
  incidentId: string,
  action: 'ACKNOWLEDGE' | 'INVESTIGATE' | 'RESOLVE',
  summary?: string,
): DemoSessionSnapshot {
  const nowIso = new Date().toISOString();
  const nextStatusMap = {
    ACKNOWLEDGE: 'ACKNOWLEDGED',
    INVESTIGATE: 'INVESTIGATING',
    RESOLVE: 'RESOLVED',
  } as const;
  const nextStatus = nextStatusMap[action];

  return {
    ...current,
    incidents: current.incidents.map((item) => {
      if (item.id !== incidentId) return item;
      return {
        ...item,
        status: nextStatus,
        acknowledgedAt: item.acknowledgedAt || nowIso,
        resolvedAt: nextStatus === 'RESOLVED' ? nowIso : item.resolvedAt,
        resolutionSummary:
          nextStatus === 'RESOLVED'
            ? summary?.trim() || 'Resolved via guided demo walkthrough'
            : item.resolutionSummary,
        timeline: [...item.timeline, `${nowIso} • STATUS_${nextStatus} — Demo responder action (${action})`],
      };
    }),
  };
}
