import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Activity,
  AlertOctagon,
  Bell,
  BookOpen,
  BrainCircuit,
  CheckCircle2,
  Compass,
  FileText,
  Play,
  RotateCcw,
  ShieldAlert,
  ShieldCheck,
  SkipForward,
} from 'lucide-react';
import { clsx } from 'clsx';
import { apiBase } from '@/lib/apiClient';
import { PublicShell } from '@/features/public/PublicShell';
import { Card, SeverityBadge, StatusBadge, formatDateTime } from '@/components/ui/Badges';
import { EvidenceDrawer } from '@/shared/components/EvidenceDrawer';
import { useDocumentMeta } from '@/shared/hooks/useDocumentMeta';
import {
  analyzeInBrowserSandbox,
  createBrowserSandboxSnapshot,
  DEMO_SCENARIOS,
  type DemoScenarioKey,
  type DemoSessionSnapshot,
  simulateInBrowserSandbox,
  transitionInBrowserSandbox,
  WALKTHROUGH_STEPS,
} from '@/features/demo/demoEngine';

type DemoTab = 'overview' | 'logs' | 'rules' | 'incidents' | 'knowledge' | 'notifications';

export function DemoWorkspacePage() {
  useDocumentMeta({
    title: 'Interactive Demo Sandbox — IncidentIQ',
    description:
      'Explore an isolated Commerce Platform incident simulation with sliding-window detection, deterministic AI hypotheses, and runbook search.',
    robots: 'index,follow',
  });

  const [backendToken, setBackendToken] = useState<string | null>(null);
  const [snapshot, setSnapshot] = useState<DemoSessionSnapshot>(() => createBrowserSandboxSnapshot());
  const [tab, setTab] = useState<DemoTab>('overview');
  const [selectedIncidentId, setSelectedIncidentId] = useState<string>(snapshot.incidents[0]?.id ?? '');
  const [kbQuery, setKbQuery] = useState('');
  const [logSearch, setLogSearch] = useState('');
  const [resolveNote, setResolveNote] = useState('Terminated blocking DB queries and verified connection pool health.');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [citedEvidence, setCitedEvidence] = useState<{
    evidenceId: string;
    type: string;
    sourceId: string;
    summary: string;
  } | null>(null);

  const [walkthroughState, setWalkthroughState] = useState<{ step: number; skipped: boolean }>(() => {
    try {
      return JSON.parse(sessionStorage.getItem('iiq_demo_walkthrough') || '{"step":1,"skipped":false}');
    } catch {
      return { step: 1, skipped: false };
    }
  });

  function updateWalkthrough(next: { step: number; skipped: boolean }) {
    setWalkthroughState(next);
    try {
      sessionStorage.setItem('iiq_demo_walkthrough', JSON.stringify(next));
    } catch {
      // ignore storage restrictions
    }
  }

  async function initDemoSession() {
    setError(null);
    setBusy(true);
    try {
      const res = await fetch(`${apiBase}/api/v1/demo/sessions`, { method: 'POST' });
      if (res.ok) {
        const created = (await res.json()) as { demoToken: string; snapshot: DemoSessionSnapshot };
        setBackendToken(created.demoToken);
        setSnapshot(created.snapshot);
        setSelectedIncidentId(created.snapshot.incidents[0]?.id ?? '');
        setBusy(false);
        return;
      }
    } catch {
      // Fall back to deterministic browser sandbox cleanly when backend server is not running
    }
    const local = createBrowserSandboxSnapshot();
    setBackendToken(null);
    setSnapshot(local);
    setSelectedIncidentId(local.incidents[0]?.id ?? '');
    setBusy(false);
  }

  useEffect(() => {
    void initDemoSession();
  }, []);

  async function runScenario(key: DemoScenarioKey) {
    setError(null);
    setBusy(true);
    try {
      if (backendToken) {
        const res = await fetch(`${apiBase}/api/v1/demo/sessions/${snapshot.sessionId}/simulate`, {
          method: 'POST',
          headers: {
            'Content-Type': 'application/json',
            'X-IncidentIQ-Demo-Token': backendToken,
          },
          body: JSON.stringify({ scenario: key }),
        });
        if (!res.ok) {
          const problem = (await res.json().catch(() => ({}))) as { detail?: string };
          throw new Error(problem.detail || `Simulation rejected (${res.status})`);
        }
        const next = (await res.json()) as DemoSessionSnapshot;
        setSnapshot(next);
        setSelectedIncidentId(next.incidents[0]?.id ?? '');
      } else {
        const next = simulateInBrowserSandbox(snapshot, key);
        setSnapshot(next);
        setSelectedIncidentId(next.incidents[0]?.id ?? '');
      }
      if (!walkthroughState.skipped && walkthroughState.step < 5) {
        updateWalkthrough({ step: 5, skipped: false });
      }
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Simulation failed');
    } finally {
      setBusy(false);
    }
  }

  async function runAnalysis(incidentId: string) {
    setError(null);
    setBusy(true);
    try {
      if (backendToken) {
        const res = await fetch(
          `${apiBase}/api/v1/demo/sessions/${snapshot.sessionId}/incidents/${incidentId}/analyze`,
          { method: 'POST', headers: { 'X-IncidentIQ-Demo-Token': backendToken } },
        );
        if (!res.ok) {
          const problem = (await res.json().catch(() => ({}))) as { detail?: string };
          throw new Error(problem.detail || `Analysis rejected (${res.status})`);
        }
        setSnapshot((await res.json()) as DemoSessionSnapshot);
      } else {
        setSnapshot(analyzeInBrowserSandbox(snapshot, incidentId));
      }
      if (!walkthroughState.skipped && walkthroughState.step < 8) {
        updateWalkthrough({ step: 8, skipped: false });
      }
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Analysis failed');
    } finally {
      setBusy(false);
    }
  }

  async function runTransition(incidentId: string, action: 'ACKNOWLEDGE' | 'INVESTIGATE' | 'RESOLVE') {
    setError(null);
    setBusy(true);
    try {
      if (backendToken) {
        const res = await fetch(
          `${apiBase}/api/v1/demo/sessions/${snapshot.sessionId}/incidents/${incidentId}/transition`,
          {
            method: 'POST',
            headers: {
              'Content-Type': 'application/json',
              'X-IncidentIQ-Demo-Token': backendToken,
            },
            body: JSON.stringify({ action, summary: resolveNote }),
          },
        );
        if (!res.ok) {
          const problem = (await res.json().catch(() => ({}))) as { detail?: string };
          throw new Error(problem.detail || `Transition failed (${res.status})`);
        }
        setSnapshot((await res.json()) as DemoSessionSnapshot);
      } else {
        setSnapshot(transitionInBrowserSandbox(snapshot, incidentId, action, resolveNote));
      }
      if (action === 'RESOLVE' && !walkthroughState.skipped) {
        updateWalkthrough({ step: 11, skipped: false });
      }
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Transition failed');
    } finally {
      setBusy(false);
    }
  }

  const selectedIncident =
    snapshot.incidents.find((i) => i.id === selectedIncidentId) ?? snapshot.incidents[0];

  const activeIncidentsCount = snapshot.incidents.filter((i) => i.status !== 'RESOLVED').length;
  const resolvedCount = snapshot.incidents.filter((i) => i.status === 'RESOLVED').length;
  const totalLogs = snapshot.services.reduce((acc, s) => acc + s.logCount, 0);
  const totalErrors = snapshot.services.reduce((acc, s) => acc + s.errorCount, 0);
  const currentStep = WALKTHROUGH_STEPS.find((s) => s.id === walkthroughState.step) ?? WALKTHROUGH_STEPS[0];

  const filteredLogs = snapshot.logs.filter(
    (l) =>
      !logSearch.trim() ||
      l.message.toLowerCase().includes(logSearch.trim().toLowerCase()) ||
      l.serviceName.toLowerCase().includes(logSearch.trim().toLowerCase()) ||
      l.traceId.toLowerCase().includes(logSearch.trim().toLowerCase()),
  );

  const filteredDocs = snapshot.knowledgeDocs.filter(
    (d) =>
      !kbQuery.trim() ||
      d.title.toLowerCase().includes(kbQuery.trim().toLowerCase()) ||
      d.excerpt.toLowerCase().includes(kbQuery.trim().toLowerCase()) ||
      d.category.toLowerCase().includes(kbQuery.trim().toLowerCase()),
  );

  return (
    <PublicShell>
      <div className="mx-auto max-w-7xl px-4 sm:px-6 py-6 space-y-5">
        {/* Sandbox Isolation & Mode Header */}
        <div className="rounded-xl border border-amber-500/35 bg-amber-500/5 p-4 flex flex-wrap items-center justify-between gap-4">
          <div className="space-y-1">
            <div className="flex flex-wrap items-center gap-2">
              <span className="rounded bg-amber-500/20 px-2 py-0.5 font-mono text-[10px] font-semibold uppercase text-amber-300">
                Synthetic Data Only &bull; Isolated Tenant ({snapshot.tenantTag})
              </span>
              <span className="rounded bg-elevated border border-border px-2 py-0.5 font-mono text-[10px] text-fg">
                Mode: {backendToken ? 'Connected Backend Demo API' : 'Deterministic Browser Sandbox'}
              </span>
            </div>
            <h1 className="text-lg sm:text-xl font-bold text-fg">
              {snapshot.projectName} — Interactive IncidentIQ Demonstration
            </h1>
            <p className="text-xs text-muted">
              Simulations ({snapshot.quota.simulationsUsed}/{snapshot.quota.maxSimulations}) &amp; AI RCA (
              {snapshot.quota.aiAnalysesUsed}/{snapshot.quota.maxAiAnalyses}) are strictly quota-capped. External
              SMTP/Slack alerts, admin APIs, and real user projects are unreachable from this sandbox.
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <button type="button" className="secondary" disabled={busy} onClick={() => void initDemoSession()}>
              <RotateCcw className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Reset Demo Session</span>
            </button>
            <Link to="/register" className="primary">
              <span>Create Full Account</span>
            </Link>
          </div>
        </div>

        {/* Guided 11-Step Walkthrough */}
        {walkthroughState.skipped ? (
          <div className="flex items-center justify-between rounded-lg border border-border bg-surface px-3.5 py-2 text-xs">
            <span className="text-muted">Guided 11-step walkthrough paused.</span>
            <button
              type="button"
              className="secondary py-1"
              onClick={() => updateWalkthrough({ ...walkthroughState, skipped: false })}
            >
              <Compass className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Resume Walkthrough</span>
            </button>
          </div>
        ) : (
          <Card className="p-3.5 border-border-strong bg-surface flex flex-wrap items-center justify-between gap-3">
            <div className="space-y-0.5 min-w-0 flex-1">
              <div className="flex items-center gap-2 text-[11px] font-mono text-fg">
                <Compass className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
                <span>
                  GUIDED WALKTHROUGH &bull; STEP {currentStep.id} OF {WALKTHROUGH_STEPS.length}
                </span>
              </div>
              <p className="text-xs font-semibold text-fg">{currentStep.title}</p>
              <p className="text-xs text-muted">{currentStep.detail}</p>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <button
                type="button"
                className="secondary py-1"
                onClick={() => {
                  setTab(currentStep.tab as DemoTab);
                  const next = Math.min(WALKTHROUGH_STEPS.length, currentStep.id + 1);
                  updateWalkthrough({ step: next, skipped: false });
                }}
              >
                <span>Open Step View &amp; Next</span>
              </button>
              <button
                type="button"
                className="secondary py-1"
                onClick={() => updateWalkthrough({ ...walkthroughState, skipped: true })}
              >
                <SkipForward className="h-3.5 w-3.5" aria-hidden="true" />
                <span>Skip Tour</span>
              </button>
            </div>
          </Card>
        )}

        {error && (
          <div role="alert" className="rounded-lg border border-red-500/40 bg-red-500/10 px-4 py-2.5 text-xs text-red-200">
            {error}
          </div>
        )}

        {/* Synthetic Scenario Control Panel */}
        <Card className="p-4 space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div>
              <h2 className="text-sm font-semibold text-fg">Trigger Controlled Synthetic Incident Scenario</h2>
              <p className="text-xs text-muted">
                Executes ingestion &rarr; sliding-window evaluation &rarr; incident creation &rarr; safe in-app notification.
              </p>
            </div>
            <span className="font-mono text-[11px] text-muted">Rate-limited • Zero external side effects</span>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-2.5">
            {DEMO_SCENARIOS.map((sc) => (
              <button
                key={sc.key}
                type="button"
                disabled={busy}
                onClick={() => void runScenario(sc.key)}
                className="rounded-lg border border-border bg-canvas hover:border-border-strong p-3 text-left transition-colors duration-150 space-y-1.5"
              >
                <div className="flex items-center justify-between gap-2">
                  <span className="inline-flex items-center gap-1 text-xs font-semibold text-fg">
                    <Play className="h-3 w-3 text-fg shrink-0" aria-hidden="true" />
                    <span className="truncate">{sc.label}</span>
                  </span>
                  <SeverityBadge severity={sc.severity} />
                </div>
                <p className="font-mono text-[10px] text-muted">{sc.service}</p>
                <p className="text-[11px] text-muted leading-snug">{sc.summary}</p>
              </button>
            ))}
          </div>
        </Card>

        {/* Tab Bar */}
        <div className="flex flex-wrap gap-1.5 border-b border-border pb-2" role="tablist" aria-label="Demo sections">
          {(
            [
              { id: 'overview', label: 'Overview & Pipeline', icon: Activity },
              { id: 'logs', label: `Logs (${snapshot.logs.length})`, icon: FileText },
              { id: 'incidents', label: `Incidents & AI RCA (${snapshot.incidents.length})`, icon: AlertOctagon },
              { id: 'rules', label: `Detection Rules (${snapshot.rules.length})`, icon: ShieldAlert },
              { id: 'knowledge', label: `Knowledge Base (${snapshot.knowledgeDocs.length})`, icon: BookOpen },
              { id: 'notifications', label: `Notifications (${snapshot.notifications.length})`, icon: Bell },
            ] as const
          ).map((item) => {
            const Icon = item.icon;
            return (
              <button
                key={item.id}
                type="button"
                role="tab"
                aria-selected={tab === item.id}
                onClick={() => setTab(item.id)}
                className={clsx(
                  'inline-flex items-center gap-1.5 rounded-md px-3 py-1.5 text-xs font-semibold transition-colors duration-150',
                  tab === item.id ? 'bg-primary text-primary-fg' : 'text-muted hover:text-fg hover:bg-surface',
                )}
              >
                <Icon className="h-3.5 w-3.5" aria-hidden="true" />
                <span>{item.label}</span>
              </button>
            );
          })}
        </div>

        {/* Overview & Pipeline Tab */}
        {tab === 'overview' && (
          <div className="space-y-4">
            <div className="grid grid-cols-2 lg:grid-cols-4 gap-3">
              <Card className="p-3.5">
                <p className="text-[11px] text-muted">Active Demo Incidents</p>
                <p className="text-2xl font-bold font-mono tabular-nums mt-1 text-red-400">{activeIncidentsCount}</p>
              </Card>
              <Card className="p-3.5">
                <p className="text-[11px] text-muted">Resolved Incidents</p>
                <p className="text-2xl font-bold font-mono tabular-nums mt-1 text-emerald-400">{resolvedCount}</p>
              </Card>
              <Card className="p-3.5">
                <p className="text-[11px] text-muted">Synthetic Events Observed</p>
                <p className="text-2xl font-bold font-mono tabular-nums mt-1">{totalLogs.toLocaleString()}</p>
              </Card>
              <Card className="p-3.5">
                <p className="text-[11px] text-muted">Error / Fatal Logs</p>
                <p className="text-2xl font-bold font-mono tabular-nums mt-1 text-amber-400">{totalErrors}</p>
              </Card>
            </div>

            <div className="grid grid-cols-1 lg:grid-cols-12 gap-4">
              <Card className="lg:col-span-7 p-4 space-y-3">
                <h3 className="text-sm font-semibold">Commerce Platform Monitored Services</h3>
                <div className="overflow-x-auto">
                  <table className="w-full text-xs text-left">
                    <thead>
                      <tr className="border-b border-border text-muted">
                        <th className="py-2 pr-3 font-medium">Service</th>
                        <th className="py-2 pr-3 font-medium">Stack</th>
                        <th className="py-2 pr-3 font-medium">Logs</th>
                        <th className="py-2 font-medium">Errors</th>
                      </tr>
                    </thead>
                    <tbody>
                      {snapshot.services.map((s) => (
                        <tr key={s.id} className="border-b border-border/50 last:border-0">
                          <td className="py-2 pr-3 font-medium text-fg">{s.name}</td>
                          <td className="py-2 pr-3 font-mono text-[11px] text-muted">{s.technologyStack}</td>
                          <td className="py-2 pr-3 font-mono tabular-nums">{s.logCount}</td>
                          <td className="py-2 font-mono tabular-nums text-red-400">{s.errorCount}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </Card>

              <Card className="lg:col-span-5 p-4 space-y-2.5">
                <h3 className="text-sm font-semibold">Latest Simulation Execution Trace</h3>
                <ol className="space-y-2 text-xs">
                  {snapshot.lastSimulationTrace.map((step, i) => (
                    <li key={i} className="rounded border border-border bg-canvas px-3 py-2 space-y-0.5">
                      <p className="font-mono text-[11px] font-semibold text-fg">{step.stage}</p>
                      <p className="text-muted">{step.detail}</p>
                    </li>
                  ))}
                </ol>
              </Card>
            </div>
          </div>
        )}

        {/* Logs Tab */}
        {tab === 'logs' && (
          <Card className="p-4 space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <h2 className="text-sm font-semibold">Synthetic Log Stream (Sanitized Structured Telemetry)</h2>
              <input
                aria-label="Filter demo logs"
                value={logSearch}
                onChange={(e) => setLogSearch(e.target.value)}
                placeholder="Search service, message or traceId..."
                className="field max-w-xs text-xs"
              />
            </div>
            <div className="overflow-x-auto">
              <table className="w-full text-xs text-left">
                <thead>
                  <tr className="border-b border-border text-muted">
                    <th className="py-2 pr-3">Time</th>
                    <th className="py-2 pr-3">Level</th>
                    <th className="py-2 pr-3">Service</th>
                    <th className="py-2 pr-3">Message</th>
                    <th className="py-2">Trace ID</th>
                  </tr>
                </thead>
                <tbody>
                  {filteredLogs.map((l) => (
                    <tr key={l.id} className="border-b border-border/50">
                      <td className="py-2 pr-3 font-mono text-[11px] text-muted whitespace-nowrap">{formatDateTime(l.occurredAt)}</td>
                      <td className="py-2 pr-3 font-mono text-[11px] font-semibold">{l.level}</td>
                      <td className="py-2 pr-3 whitespace-nowrap">{l.serviceName}</td>
                      <td className="py-2 pr-3 font-mono text-[11px]">{l.message}</td>
                      <td className="py-2 font-mono text-[11px] text-muted">{l.traceId}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </Card>
        )}

        {/* Incidents & AI RCA Tab */}
        {tab === 'incidents' && (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-4">
            <Card className="lg:col-span-5 p-3 space-y-2">
              <h2 className="text-xs font-semibold uppercase tracking-wider text-muted px-1">
                Demo Incidents
              </h2>
              {snapshot.incidents.map((inc) => (
                <button
                  key={inc.id}
                  type="button"
                  onClick={() => setSelectedIncidentId(inc.id)}
                  className={clsx(
                    'w-full text-left rounded-lg border p-3 space-y-1.5 transition-colors duration-150',
                    selectedIncident?.id === inc.id
                      ? 'border-border-strong bg-accent'
                      : 'border-border bg-canvas hover:bg-elevated',
                  )}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-mono text-xs font-semibold text-fg">{inc.reference}</span>
                    <div className="flex gap-1.5">
                      <SeverityBadge severity={inc.severity} />
                      <StatusBadge status={inc.status} />
                    </div>
                  </div>
                  <p className="text-xs font-medium text-fg">{inc.title}</p>
                  <p className="text-[11px] text-muted">{inc.serviceName}</p>
                </button>
              ))}
            </Card>

            <Card className="lg:col-span-7 p-4 space-y-4">
              {selectedIncident ? (
                <>
                  <div className="flex flex-wrap items-start justify-between gap-3 border-b border-border pb-3">
                    <div>
                      <div className="flex items-center gap-2">
                        <span className="font-mono text-xs text-fg">{selectedIncident.reference}</span>
                        <SeverityBadge severity={selectedIncident.severity} />
                        <StatusBadge status={selectedIncident.status} />
                      </div>
                      <h3 className="text-base font-bold mt-1">{selectedIncident.title}</h3>
                      <p className="text-xs text-muted">
                        Service: {selectedIncident.serviceName} &bull; Fingerprint:{' '}
                        <code className="font-mono">{selectedIncident.fingerprint}</code>
                      </p>
                    </div>

                    <div className="flex flex-wrap gap-1.5">
                      {selectedIncident.status === 'OPEN' && (
                        <button
                          type="button"
                          className="secondary"
                          disabled={busy}
                          onClick={() => void runTransition(selectedIncident.id, 'ACKNOWLEDGE')}
                        >
                          Acknowledge
                        </button>
                      )}
                      {selectedIncident.status !== 'RESOLVED' && (
                        <>
                          <button
                            type="button"
                            className="secondary"
                            disabled={busy}
                            onClick={() => void runTransition(selectedIncident.id, 'INVESTIGATE')}
                          >
                            Investigate
                          </button>
                          <button
                            type="button"
                            className="primary"
                            disabled={busy}
                            onClick={() => void runAnalysis(selectedIncident.id)}
                          >
                            <BrainCircuit className="h-3.5 w-3.5" aria-hidden="true" />
                            <span>Run Deterministic AI RCA</span>
                          </button>
                        </>
                      )}
                    </div>
                  </div>

                  {selectedIncident.status !== 'RESOLVED' && (
                    <div className="flex flex-wrap items-center gap-2 rounded-lg border border-border bg-canvas p-3">
                      <input
                        aria-label="Resolution summary"
                        value={resolveNote}
                        onChange={(e) => setResolveNote(e.target.value)}
                        className="field flex-1 text-xs"
                      />
                      <button
                        type="button"
                        className="primary"
                        disabled={busy}
                        onClick={() => void runTransition(selectedIncident.id, 'RESOLVE')}
                      >
                        <CheckCircle2 className="h-3.5 w-3.5" aria-hidden="true" />
                        <span>Resolve Incident</span>
                      </button>
                    </div>
                  )}

                  {selectedIncident.analysis && (
                    <div className="rounded-lg border border-border-strong bg-canvas p-3.5 space-y-3">
                      <div className="flex items-center justify-between gap-2">
                        <span className="font-semibold text-xs text-fg flex items-center gap-1.5">
                          <ShieldCheck className="h-4 w-4" aria-hidden="true" />
                          <span>Deterministic AI Investigation Report</span>
                        </span>
                        <span className="font-mono text-[10px] text-amber-400">{selectedIncident.analysis.mode}</span>
                      </div>
                      <p className="text-xs text-fg">{selectedIncident.analysis.summary}</p>
                      {selectedIncident.analysis.hypotheses.map((h) => (
                        <div key={h.hypothesisId} className="rounded border border-border bg-surface p-3 space-y-2 text-xs">
                          <div className="flex items-center justify-between">
                            <span className="font-semibold">{h.title}</span>
                            <span className="font-mono text-[10px] text-emerald-400">Confidence: {h.confidence}</span>
                          </div>
                          <p className="text-muted">{h.description}</p>
                          <div className="flex flex-wrap gap-1.5">
                            {h.evidenceIds.map((eid) => (
                              <button
                                key={eid}
                                type="button"
                                className="rounded border border-border-strong bg-elevated px-2 py-0.5 font-mono text-[11px] text-fg hover:bg-accent"
                                onClick={() =>
                                  setCitedEvidence({
                                    evidenceId: eid,
                                    type: 'SYNTHETIC_LOG',
                                    sourceId: selectedIncident.fingerprint,
                                    summary: `Grounded synthetic telemetry citation ${eid} for ${selectedIncident.serviceName} (${selectedIncident.title})`,
                                  })
                                }
                              >
                                Cite [{eid}]
                              </button>
                            ))}
                          </div>
                        </div>
                      ))}
                    </div>
                  )}

                  <div className="space-y-1.5">
                    <h4 className="text-xs font-semibold text-muted">Audit Timeline</h4>
                    <ul className="space-y-1 text-xs font-mono">
                      {selectedIncident.timeline.map((line, i) => (
                        <li key={i} className="rounded bg-canvas border border-border/60 px-2.5 py-1.5 text-[11px]">
                          {line}
                        </li>
                      ))}
                    </ul>
                  </div>
                </>
              ) : null}
            </Card>
          </div>
        )}

        {/* Detection Rules Tab */}
        {tab === 'rules' && (
          <Card className="p-4 space-y-3">
            <h2 className="text-sm font-semibold">Active Commerce Platform Detection Rules</h2>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
              {snapshot.rules.map((r) => (
                <div key={r.id} className="rounded-lg border border-border bg-canvas p-3 space-y-1.5 text-xs">
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-semibold text-fg">{r.name}</span>
                    <SeverityBadge severity={r.severity} />
                  </div>
                  <p className="font-mono text-[11px] text-muted">
                    {r.ruleType} &bull; {r.expression} &bull; window={r.windowSeconds}s
                  </p>
                </div>
              ))}
            </div>
          </Card>
        )}

        {/* Knowledge Tab */}
        {tab === 'knowledge' && (
          <Card className="p-4 space-y-3">
            <div className="flex flex-wrap items-center justify-between gap-3">
              <div>
                <h2 className="text-sm font-semibold">Synthetic Runbooks &amp; Postmortems (Demo Search)</h2>
                <p className="text-xs text-muted">
                  Production runtime uses pgvector cosine similarity + PostgreSQL GIN tsvector Reciprocal Rank Fusion.
                </p>
              </div>
              <input
                aria-label="Search demo runbooks"
                value={kbQuery}
                onChange={(e) => setKbQuery(e.target.value)}
                placeholder="Search HikariPool, Redis, RS256..."
                className="field max-w-xs text-xs"
              />
            </div>
            <div className="space-y-2.5">
              {filteredDocs.map((doc) => (
                <div key={doc.id} className="rounded-lg border border-border bg-canvas p-3.5 space-y-1 text-xs">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <span className="font-semibold text-fg">{doc.title}</span>
                    <span className="font-mono text-[11px] text-emerald-400">
                      {doc.documentType} &bull; {doc.category} &bull; score={doc.relevanceScore.toFixed(2)}
                    </span>
                  </div>
                  <p className="text-muted leading-relaxed">{doc.excerpt}</p>
                </div>
              ))}
            </div>
          </Card>
        )}

        {/* Notifications Tab */}
        {tab === 'notifications' && (
          <Card className="p-4 space-y-2.5">
            <h2 className="text-sm font-semibold">Demo Notifications (External SMTP/Webhook Disabled)</h2>
            {snapshot.notifications.map((n) => (
              <div key={n.id} className="rounded-lg border border-border bg-canvas p-3 text-xs space-y-1">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="font-semibold text-fg">{n.title}</span>
                  <div className="flex items-center gap-2">
                    <SeverityBadge severity={n.severity} />
                    <span className="font-mono text-[10px] text-amber-300">External Alert Suppressed</span>
                  </div>
                </div>
                <p className="text-muted">{n.summary}</p>
                <p className="font-mono text-[10px] text-muted">{formatDateTime(n.createdAt)}</p>
              </div>
            ))}
          </Card>
        )}
      </div>

      <EvidenceDrawer
        evidenceId={citedEvidence?.evidenceId ?? null}
        evidence={citedEvidence ? [citedEvidence] : []}
        onClose={() => setCitedEvidence(null)}
      />
    </PublicShell>
  );
}
