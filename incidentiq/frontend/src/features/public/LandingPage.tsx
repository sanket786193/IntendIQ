import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Activity,
  AlertOctagon,
  ArrowRight,
  BarChart3,
  Bell,
  BookOpen,
  BrainCircuit,
  CheckCircle2,
  Database,
  ExternalLink,
  FileText,
  Layers,
  Lock,
  Play,
  Server,
  ShieldAlert,
  ShieldCheck,
  Terminal,
  X,
} from 'lucide-react';
import { clsx } from 'clsx';
import { useDocumentMeta } from '@/shared/hooks/useDocumentMeta';
import { GITHUB_REPO_URL, PublicShell } from '@/features/public/PublicShell';

const PAIN_POINTS = [
  {
    title: 'High-Volume Log Noise',
    detail: 'Services emit thousands of structured events per minute, burying stack traces during outages.',
  },
  {
    title: 'Alert Storms & Duplicates',
    detail: 'Naive per-log alerts trigger duplicate pages instead of deduplicated failure episodes.',
  },
  {
    title: 'Fragile Event Pipelines',
    detail: 'Writing directly to Kafka inside HTTP handlers drops events or creates split-brain state.',
  },
  {
    title: 'Fragmented Investigation Context',
    detail: 'Engineers bounce between log viewers, incident trackers, runbook wikis, and webhook logs.',
  },
  {
    title: 'Lost Institutional Memory',
    detail: 'Past postmortems sit unindexed while recurring database pool or Redis failures hit new responders.',
  },
  {
    title: 'Untrusted AI Wrappers',
    detail: 'Unbounded LLM integrations hallucinate citations, leak secrets, or cross tenant boundaries.',
  },
];

const FEATURE_CARDS = [
  {
    icon: Terminal,
    title: 'High-Throughput Log Ingestion',
    detail:
      'Service API key authentication (HMAC-SHA256), schema validation, secret scrubbing, SHA-256 deduplication, and atomic PostgreSQL + Outbox persistence.',
  },
  {
    icon: ShieldAlert,
    title: 'Automatic Incident Detection',
    detail:
      'Sliding-window rules for ERROR_COUNT, ERROR_RATE, LATENCY_THRESHOLD, and CRITICAL_EVENT with deterministic fingerprinting and cooldowns.',
  },
  {
    icon: AlertOctagon,
    title: 'Incident Management Workspace',
    detail:
      'State-machine transitions (OPEN to RESOLVED/MERGED), optimistic locking (version), timelines, comments, evidence attachments, and postmortems.',
  },
  {
    icon: BrainCircuit,
    title: 'AI Root Cause Investigation',
    detail:
      'Lease-backed Spring AI jobs (OpenAI, Ollama, deterministic test adapter) with context sanitization, call-capped read-only tools, and 9-stage citation validation.',
  },
  {
    icon: Database,
    title: 'RAG Historical Knowledge',
    detail:
      'Heading-aware chunking, pgvector cosine similarity + PostgreSQL GIN tsvector keyword search merged via Reciprocal Rank Fusion (RRF).',
  },
  {
    icon: Bell,
    title: 'Real-Time Operational Notifications',
    detail:
      'Bearer-authenticated Server-Sent Events (SSE), quiet hours, SMTP email, and AES-GCM encrypted HMAC webhooks with DNS/SSRF validation.',
  },
  {
    icon: Lock,
    title: 'Project-Scoped Security',
    detail:
      'Dual Spring Security filter chains isolating M2M service keys from RS256 JWTs, Argon2id hashing, refresh reuse revocation, and 4-role project RBAC.',
  },
  {
    icon: BarChart3,
    title: 'Operational Analytics',
    detail:
      'Period-bounded SQL rollups for MTTD, MTTA, MTTR, recurrence rates, and Redis Cache-Aside summaries isolated per user and project.',
  },
];

const PIPELINE_STEPS = [
  { step: '01', title: 'Application Logs', meta: 'X-IncidentIQ-API-Key' },
  { step: '02', title: 'Secure Ingestion', meta: 'Sanitize + SHA-256 Dedup' },
  { step: '03', title: 'PostgreSQL + Outbox', meta: 'Atomic TX + SKIP LOCKED' },
  { step: '04', title: 'Kafka Processing', meta: 'v1 Topics + Receipts + DLT' },
  { step: '05', title: 'Incident Detection', meta: 'Sliding Window + Fingerprint' },
  { step: '06', title: 'AI RCA & Hybrid RAG', meta: 'pgvector + Citation Validator' },
  { step: '07', title: 'SSE & Alerts', meta: 'Live Stream + Email / Webhook' },
  { step: '08', title: 'Triage & Resolution', meta: 'Timeline + MTTA / MTTR' },
];

const SCREENSHOTS = [
  {
    id: 'overview',
    title: 'Overview Dashboard',
    caption: 'Real-time operational KPIs, log/incident trends, observed service error rates, and connected SSE stream.',
    src: '/screenshots/overview.png',
    badge: 'Desktop 1440px &bull; Synthetic Data',
  },
  {
    id: 'incident',
    title: 'Incident Investigation Workspace',
    caption: 'Lifecycle actions, detection evidence summary, audit timeline, responder notes, and AI RCA slot.',
    src: '/screenshots/incident.png',
    badge: 'Desktop 1440px &bull; Synthetic Data',
  },
  {
    id: 'mobile-logs',
    title: 'Mobile Log Explorer',
    caption: 'Responsive keyset cursor log search with trace/correlation filters and stack trace inspection.',
    src: '/screenshots/mobile-logs.png',
    badge: 'Mobile 375px &bull; Synthetic Data',
  },
];

const TECH_STACK = [
  { group: 'Backend Core', items: ['Java 21', 'Spring Boot 4.2', 'Spring Security (RS256)', 'Spring Data JPA & JDBC', 'Flyway (V1–V11)'] },
  { group: 'Messaging & Data', items: ['PostgreSQL 16 + pgvector', 'Apache Kafka 3.8 KRaft', 'Redis 7.4 + Lua Scripts', 'Transactional Outbox', 'Resilience4j'] },
  { group: 'AI & Knowledge', items: ['Spring AI 2.1', 'OpenAI & Ollama Adapters', 'PostgreSQL GIN FTS', 'Reciprocal Rank Fusion', '9-Stage Citation Validator'] },
  { group: 'Frontend & Infra', items: ['React 18 & TypeScript', 'Vite 6 & Tailwind CSS', 'TanStack Query & Table', 'Docker Compose & Nginx', 'Prometheus, Grafana & OTel'] },
];

export function LandingPage() {
  useDocumentMeta({
    title: 'IncidentIQ — Detect. Investigate. Resolve.',
    description:
      'AI-powered incident management built for modern engineering teams using Java 21, Spring Boot, Kafka, PostgreSQL pgvector, and Spring AI.',
    robots: 'index,follow',
  });

  const [selectedShot, setSelectedShot] = useState(SCREENSHOTS[0]);
  const [lightboxShot, setLightboxShot] = useState<(typeof SCREENSHOTS)[number] | null>(null);
  const dialogRef = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    if (lightboxShot && !dialog.open) {
      dialog.showModal();
    } else if (!lightboxShot && dialog.open) {
      dialog.close();
    }
  }, [lightboxShot]);

  return (
    <PublicShell>
      {/* Hero Section */}
      <section className="border-b border-border bg-canvas">
        <div className="mx-auto max-w-7xl px-4 sm:px-6 py-12 lg:py-16 grid grid-cols-1 lg:grid-cols-12 gap-8 items-center">
          <div className="lg:col-span-6 space-y-5">
            <div className="inline-flex items-center gap-2 rounded-full border border-border bg-surface px-3 py-1 text-[11px] font-mono text-muted">
              <span className="h-2 w-2 rounded-full bg-emerald-500" aria-hidden="true" />
              <span>Java 21 Modular Monolith &bull; Release v1.0.0-rc1</span>
            </div>

            <h1 className="text-4xl sm:text-5xl lg:text-[56px] font-bold tracking-tight text-fg leading-[1.08]">
              Detect. Investigate. Resolve.
            </h1>

            <p className="text-sm sm:text-base text-muted leading-relaxed max-w-xl">
              AI-powered incident management built for modern engineering teams. Detect production failures
              automatically, run evidence-grounded AI root cause analysis, and retrieve relevant runbooks
              from a unified operational workspace.
            </p>

            <div className="flex flex-wrap items-center gap-3 pt-1">
              <Link to="/demo" className="primary px-4 py-2.5 text-sm">
                <Play className="h-4 w-4" aria-hidden="true" />
                <span>Explore Live Demo</span>
              </Link>
              <Link to="/docs/architecture" className="secondary px-4 py-2.5 text-sm">
                <Layers className="h-4 w-4" aria-hidden="true" />
                <span>View Architecture</span>
              </Link>
              <Link to="/docs" className="text-xs font-medium text-muted hover:text-fg px-2 py-2 inline-flex items-center gap-1">
                <span>Read Docs</span>
                <ArrowRight className="h-3.5 w-3.5" aria-hidden="true" />
              </Link>
            </div>

            <div className="grid grid-cols-3 gap-3 pt-4 border-t border-border/70 text-xs">
              <div>
                <p className="font-mono font-bold text-fg tabular-nums">13 Modules</p>
                <p className="text-[11px] text-muted">35 ArchUnit rules verified</p>
              </div>
              <div>
                <p className="font-mono font-bold text-fg tabular-nums">11 Migrations</p>
                <p className="text-[11px] text-muted">Flyway + PostgreSQL pgvector</p>
              </div>
              <div>
                <p className="font-mono font-bold text-fg tabular-nums">9-Stage Guard</p>
                <p className="text-[11px] text-muted">Zero ungrounded citations</p>
              </div>
            </div>
          </div>

          <div className="lg:col-span-6 space-y-2.5">
            <div className="rounded-xl border border-border bg-surface overflow-hidden shadow-xl">
              <div className="flex items-center justify-between border-b border-border bg-sidebar px-3 py-2">
                <div className="flex items-center gap-1.5 text-[11px] font-mono text-muted">
                  <Activity className="h-3.5 w-3.5 text-fg" aria-hidden="true" />
                  <span>{selectedShot.title}</span>
                </div>
                <span className="rounded border border-amber-500/30 bg-amber-500/10 px-2 py-0.5 font-mono text-[10px] text-amber-300">
                  Real Capture &bull; Synthetic Data
                </span>
              </div>
              <button
                type="button"
                onClick={() => setLightboxShot(selectedShot)}
                className="block w-full text-left bg-canvas cursor-zoom-in"
                aria-label={`Inspect enlarged ${selectedShot.title} screenshot`}
              >
                <img
                  src={selectedShot.src}
                  alt={`${selectedShot.title} screenshot showing IncidentIQ synthetic workspace`}
                  className="w-full h-[290px] sm:h-[340px] object-cover object-top"
                />
              </button>
              <div className="flex flex-wrap items-center justify-between gap-2 border-t border-border bg-sidebar px-3 py-2">
                <div className="flex gap-1.5" role="tablist" aria-label="Application preview screens">
                  {SCREENSHOTS.map((shot) => (
                    <button
                      key={shot.id}
                      type="button"
                      role="tab"
                      aria-selected={selectedShot.id === shot.id}
                      onClick={() => setSelectedShot(shot)}
                      className={clsx(
                        'rounded px-2.5 py-1 text-[11px] font-medium transition-colors duration-150',
                        selectedShot.id === shot.id
                          ? 'bg-primary text-primary-fg'
                          : 'bg-elevated text-muted hover:text-fg',
                      )}
                    >
                      {shot.title}
                    </button>
                  ))}
                </div>
                <span className="text-[11px] text-muted">Click image to enlarge</span>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Problem & Solution */}
      <section className="border-b border-border bg-surface/40">
        <div className="mx-auto max-w-7xl px-4 sm:px-6 py-12 space-y-10">
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-8 items-start">
            <div className="lg:col-span-5 space-y-3">
              <p className="font-mono text-xs uppercase tracking-wider text-muted">
                Why IncidentIQ
              </p>
              <h2 className="text-2xl font-bold tracking-tight text-fg">
                Solving Fragmented Telemetry &amp; Slow Root Cause Triage
              </h2>
              <p className="text-sm text-muted leading-relaxed">
                During production incidents, engineering teams lose minutes correlating log bursts,
                fighting duplicate alerts, and searching stale postmortems—while naive LLM wrappers
                risk hallucinated remediation or cross-tenant exposure.
              </p>
              <div className="rounded-lg border border-border bg-surface p-4 space-y-2 text-xs">
                <p className="font-semibold text-fg flex items-center gap-1.5">
                  <CheckCircle2 className="h-4 w-4 text-emerald-400" aria-hidden="true" />
                  <span>Unified Modular Solution</span>
                </p>
                <p className="text-muted leading-relaxed">
                  IncidentIQ pairs atomic PostgreSQL + Transactional Outbox log persistence with Kafka
                  sliding-window detection, strict incident state transitions, hybrid pgvector RAG, and
                  real-time SSE updates—all inside one cleanly bounded Java 21 deployment unit.
                </p>
              </div>
            </div>

            <div className="lg:col-span-7 grid grid-cols-1 sm:grid-cols-2 gap-3">
              {PAIN_POINTS.map((item) => (
                <div key={item.title} className="rounded-lg border border-border bg-surface p-4 space-y-1.5">
                  <h3 className="text-xs font-semibold text-fg">{item.title}</h3>
                  <p className="text-xs text-muted leading-relaxed">{item.detail}</p>
                </div>
              ))}
            </div>
          </div>
        </div>
      </section>

      {/* 8 Core Capabilities */}
      <section id="features" className="border-b border-border bg-canvas">
        <div className="mx-auto max-w-7xl px-4 sm:px-6 py-12 space-y-6">
          <div className="max-w-2xl space-y-2">
            <p className="font-mono text-xs uppercase tracking-wider text-muted">
              Implemented Platform Capabilities
            </p>
            <h2 className="text-2xl font-bold tracking-tight text-fg">
              Built for Real Production Engineering Workflows
            </h2>
            <p className="text-sm text-muted">
              Every capability below maps directly to verified Spring Boot modules, Flyway migrations,
              and React operational views in the repository.
            </p>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3.5">
            {FEATURE_CARDS.map((feat) => {
              const Icon = feat.icon;
              return (
                <article
                  key={feat.title}
                  className="rounded-lg border border-border bg-surface p-4 space-y-2.5 flex flex-col justify-between"
                >
                  <div className="space-y-2">
                    <div className="h-8 w-8 rounded-md bg-elevated border border-border flex items-center justify-center text-fg">
                      <Icon className="h-4 w-4" aria-hidden="true" />
                    </div>
                    <h3 className="text-sm font-semibold text-fg">{feat.title}</h3>
                    <p className="text-xs text-muted leading-relaxed">{feat.detail}</p>
                  </div>
                </article>
              );
            })}
          </div>
        </div>
      </section>

      {/* How It Works Pipeline */}
      <section id="how-it-works" className="border-b border-border bg-surface/40">
        <div className="mx-auto max-w-7xl px-4 sm:px-6 py-12 space-y-6">
          <div className="flex flex-wrap items-end justify-between gap-4">
            <div className="space-y-1.5">
              <p className="font-mono text-xs uppercase tracking-wider text-muted">
                Event-Driven Pipeline
              </p>
              <h2 className="text-2xl font-bold tracking-tight text-fg">
                From Structured Log Ingestion to Grounded Resolution
              </h2>
            </div>
            <Link to="/demo" className="secondary">
              <Play className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Simulate This Pipeline</span>
            </Link>
          </div>

          <ol className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3">
            {PIPELINE_STEPS.map((item) => (
              <li
                key={item.step}
                className="rounded-lg border border-border bg-surface p-3.5 space-y-1.5"
              >
                <div className="flex items-center justify-between text-[11px] font-mono">
                  <span className="text-fg font-semibold">STAGE {item.step}</span>
                  <span className="text-muted">Async / TX</span>
                </div>
                <p className="text-sm font-semibold text-fg">{item.title}</p>
                <p className="font-mono text-[11px] text-muted">{item.meta}</p>
              </li>
            ))}
          </ol>
        </div>
      </section>

      {/* Real Application Screenshots */}
      <section className="border-b border-border bg-canvas">
        <div className="mx-auto max-w-7xl px-4 sm:px-6 py-12 space-y-6">
          <div className="flex flex-wrap items-end justify-between gap-4">
            <div className="space-y-1.5">
              <p className="font-mono text-xs uppercase tracking-wider text-muted">
                Product Interface
              </p>
              <h2 className="text-2xl font-bold tracking-tight text-fg">
                Verified Captures from the Running Workspace
              </h2>
              <p className="text-xs text-muted max-w-2xl">
                Screenshots captured using synthetic telemetry from an isolated test project. Additional
                screens (Detection Rules, AI RCA Report, Knowledge Search, Analytics) can be explored in{' '}
                the interactive <Link to="/demo" className="text-fg underline underline-offset-2 hover:opacity-80">Demo Workspace</Link>.
              </p>
            </div>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            {SCREENSHOTS.map((shot) => (
              <figure key={shot.id} className="rounded-lg border border-border bg-surface overflow-hidden flex flex-col">
                <button
                  type="button"
                  onClick={() => setLightboxShot(shot)}
                  className="bg-canvas border-b border-border cursor-zoom-in overflow-hidden"
                  aria-label={`Zoom ${shot.title}`}
                >
                  <img
                    src={shot.src}
                    alt={`${shot.title} capture`}
                    loading="lazy"
                    className="w-full h-52 object-cover object-top hover:scale-[1.01] transition-transform"
                  />
                </button>
                <figcaption className="p-3.5 space-y-1 flex-1">
                  <div className="flex items-center justify-between gap-2">
                    <span className="text-xs font-semibold text-fg">{shot.title}</span>
                    <span className="font-mono text-[10px] text-muted">PNG</span>
                  </div>
                  <p className="text-xs text-muted leading-relaxed">{shot.caption}</p>
                </figcaption>
              </figure>
            ))}
          </div>
        </div>
      </section>

      {/* Tech Stack & Architecture Summary */}
      <section id="architecture" className="border-b border-border bg-surface/40">
        <div className="mx-auto max-w-7xl px-4 sm:px-6 py-12 space-y-8">
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-8">
            <div className="lg:col-span-5 space-y-3">
              <p className="font-mono text-xs uppercase tracking-wider text-muted">
                System Architecture
              </p>
              <h2 className="text-2xl font-bold tracking-tight text-fg">
                Hexagonal Modular Monolith &amp; Strict Guarantees
              </h2>
              <p className="text-sm text-muted leading-relaxed">
                Domain models remain framework-free; controllers and Kafka listeners delegate strictly via
                inbound ports, while PostgreSQL, Kafka, Redis, SMTP, and Spring AI live behind outbound
                adapters guarded by ArchUnit fitness checks.
              </p>
              <div className="space-y-2 text-xs text-muted pt-1">
                <div className="flex items-center gap-2">
                  <Server className="h-3.5 w-3.5 text-fg shrink-0" aria-hidden="true" />
                  <span>Outbox <code className="font-mono text-fg">FOR UPDATE SKIP LOCKED</code> + consumer receipts</span>
                </div>
                <div className="flex items-center gap-2">
                  <ShieldCheck className="h-3.5 w-3.5 text-emerald-400 shrink-0" aria-hidden="true" />
                  <span>Fail-fast <code className="font-mono text-fg">prod</code> config guard, SSRF blocking &amp; AES-GCM secrets</span>
                </div>
                <div className="flex items-center gap-2">
                  <FileText className="h-3.5 w-3.5 text-amber-400 shrink-0" aria-hidden="true" />
                  <span>Prometheus metrics, OpenTelemetry traces &amp; graceful shutdown</span>
                </div>
              </div>
              <div className="pt-2">
                <Link to="/docs/architecture" className="secondary">
                  <BookOpen className="h-3.5 w-3.5" aria-hidden="true" />
                  <span>Explore Full Architecture Docs</span>
                </Link>
              </div>
            </div>

            <div className="lg:col-span-7 grid grid-cols-1 sm:grid-cols-2 gap-3.5">
              {TECH_STACK.map((group) => (
                <div key={group.group} className="rounded-lg border border-border bg-surface p-4 space-y-2.5">
                  <h3 className="text-xs font-mono uppercase tracking-wider text-fg">{group.group}</h3>
                  <ul className="space-y-1.5 text-xs text-muted">
                    {group.items.map((tech) => (
                      <li key={tech} className="flex items-center gap-2">
                        <span className="h-1.5 w-1.5 rounded-full bg-fg/70 shrink-0" aria-hidden="true" />
                        <span className="text-fg">{tech}</span>
                      </li>
                    ))}
                  </ul>
                </div>
              ))}
            </div>
          </div>
        </div>
      </section>

      {/* Final CTA */}
      <section className="bg-canvas">
        <div className="mx-auto max-w-5xl px-4 sm:px-6 py-12">
          <div className="rounded-xl border border-border bg-surface p-6 sm:p-8 flex flex-col md:flex-row items-start md:items-center justify-between gap-6">
            <div className="space-y-1.5 max-w-xl">
              <h2 className="text-xl font-bold text-fg">
                Inspect IncidentIQ Live or Run the Full Docker Stack Locally
              </h2>
              <p className="text-xs sm:text-sm text-muted leading-relaxed">
                Trigger synthetic e-commerce failures in the interactive demo sandbox, read integration
                examples in Java/Go/Python/Node.js, or boot PostgreSQL pgvector + Kafka + Redis locally.
              </p>
            </div>
            <div className="flex flex-wrap gap-2.5 shrink-0">
              <Link to="/demo" className="primary">
                <Play className="h-3.5 w-3.5" aria-hidden="true" />
                <span>Explore Demo</span>
              </Link>
              <Link to="/register" className="secondary">
                <span>Create Account</span>
              </Link>
              <Link to="/docs" className="secondary">
                <span>Documentation</span>
              </Link>
              <a
                href={GITHUB_REPO_URL}
                target="_blank"
                rel="noreferrer"
                className="secondary"
              >
                <span>Source Code</span>
                <ExternalLink className="h-3 w-3" aria-hidden="true" />
              </a>
            </div>
          </div>
        </div>
      </section>

      {/* Native Accessible Lightbox Dialog */}
      <dialog
        ref={dialogRef}
        onCancel={(e) => {
          e.preventDefault();
          setLightboxShot(null);
        }}
        onClick={(e) => {
          if (e.target === dialogRef.current) setLightboxShot(null);
        }}
        aria-label={lightboxShot?.title ?? 'Screenshot preview'}
        className="w-full max-w-5xl rounded-xl border border-border bg-surface p-0 text-fg shadow-2xl"
      >
        {lightboxShot && (
          <div>
            <div className="flex items-center justify-between border-b border-border px-4 py-3">
              <div>
                <h3 className="text-sm font-semibold">{lightboxShot.title}</h3>
                <p className="text-xs text-muted">{lightboxShot.caption}</p>
              </div>
              <button
                type="button"
                className="secondary h-8 w-8 p-0"
                aria-label="Close screenshot preview"
                onClick={() => setLightboxShot(null)}
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            <div className="bg-canvas p-3 max-h-[80vh] overflow-auto">
              <img
                src={lightboxShot.src}
                alt={lightboxShot.title}
                className="mx-auto max-w-full rounded border border-border"
              />
            </div>
          </div>
        )}
      </dialog>
    </PublicShell>
  );
}
