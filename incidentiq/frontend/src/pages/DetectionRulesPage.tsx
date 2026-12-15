import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link, useSearchParams } from 'react-router-dom';
import { Play, ShieldPlus } from 'lucide-react';
import { clsx } from 'clsx';
import { useProject } from '@/context/ProjectContext';
import { detectionApi } from '@/lib/endpoints';
import { ApiError } from '@/lib/apiClient';
import type { RuleSimulationResult } from '@/types/api';
import { Card, SeverityBadge, StatusBadge, formatDateTime } from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, LoadingPanel, PageHeader } from '@/components/ui/DataState';
import { RuleEditor } from '@/features/Rules';
import { buildProjectPath, useResolvedProjectId } from '@/shared/hooks/useProjectPath';
import { FeatureDiscoveryBanner } from '@/shared/components/FeatureDiscoveryBanner';

export function DetectionRulesPage() {
  const { activeProject } = useProject();
  const projectId = useResolvedProjectId();
  const [params] = useSearchParams();
  const service = params.get('serviceId');
  const queryClient = useQueryClient();

  const canManage =
    activeProject?.currentUserRole === 'OWNER' || activeProject?.currentUserRole === 'MAINTAINER';
  const [tab, setTab] = useState<'rules' | 'episodes'>('rules');
  const [mutError, setMutError] = useState<string | null>(null);
  const [simResult, setSimResult] = useState<(RuleSimulationResult & { ruleName: string }) | null>(null);
  const [selectedCandidateId, setSelectedCandidateId] = useState<string | null>(null);

  useEffect(() => {
    setSimResult(null);
    setMutError(null);
    setSelectedCandidateId(null);
  }, [projectId]);

  const rulesQuery = useQuery({
    queryKey: ['rules', projectId],
    queryFn: () => detectionApi.listRules(projectId!),
    enabled: Boolean(projectId),
  });

  const historyQuery = useQuery({
    queryKey: ['detections', projectId, service],
    queryFn: () => detectionApi.listDetections(projectId!, { serviceId: service || undefined }),
    enabled: Boolean(projectId && tab === 'episodes'),
  });

  const candidateEvidenceQuery = useQuery({
    queryKey: ['detections', projectId, selectedCandidateId, 'evidence'],
    queryFn: () => detectionApi.getDetectionEvidence(projectId!, selectedCandidateId!),
    enabled: Boolean(projectId && selectedCandidateId),
  });

  const initMut = useMutation({
    mutationFn: () => detectionApi.initDefaults(projectId!),
    onSuccess: () => {
      setMutError(null);
      void queryClient.invalidateQueries({ queryKey: ['rules', projectId] });
    },
    onError: (err) => setMutError(err instanceof ApiError ? err.message : 'Failed to initialize default rules'),
  });

  const simMut = useMutation({
    mutationFn: async (rule: { id: string; name: string }) => {
      const res = await detectionApi.simulateRule(projectId!, rule.id, 24);
      setMutError(null);
      setSimResult({ ...res, ruleName: rule.name });
    },
    onError: (err) => setMutError(err instanceof ApiError ? err.message : 'Rule simulation failed'),
  });

  if (!projectId) {
    return <EmptyPanel title="No project selected" description="Select a project first." />;
  }

  return (
    <div className="space-y-4">
      <PageHeader
        title="Detection Rules & Episodes"
        subtitle="Deterministic sliding-window error count, error rate, latency spike & critical FATAL matchers"
        actions={
          canManage && (
            <button
              type="button"
              onClick={() => initMut.mutate()}
              disabled={initMut.isPending}
              className="primary"
            >
              <ShieldPlus className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Initialize Default Rules</span>
            </button>
          )
        }
      />

      <div className="flex gap-1 border-b border-border pb-2" role="tablist" aria-label="Detection sections">
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'rules'}
          onClick={() => setTab('rules')}
          className={clsx(
            'rounded-md px-3 py-1.5 text-xs font-semibold transition-colors duration-150',
            tab === 'rules' ? 'bg-accent text-fg border border-border' : 'text-muted hover:text-fg border border-transparent',
          )}
        >
          Configured Rules
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'episodes'}
          onClick={() => setTab('episodes')}
          className={clsx(
            'rounded-md px-3 py-1.5 text-xs font-semibold transition-colors duration-150',
            tab === 'episodes' ? 'bg-accent text-fg border border-border' : 'text-muted hover:text-fg border border-transparent',
          )}
        >
          Detection Episodes History
        </button>
      </div>

      {mutError && <ErrorPanel message={mutError} />}

      <FeatureDiscoveryBanner
        storageKey="detection"
        title="Sliding-Window Detection"
        summary="Rules group matching logs by fingerprint or service within a rolling window and suppress duplicate alerts during cooldowns."
        docHref="/docs/detection-rules"
        docLabel="Rule syntax docs"
      />

      {tab === 'rules' ? (
        <div className="space-y-4">
          {canManage && (
            <Card>
              <RuleEditor project={projectId} />
            </Card>
          )}

          {simResult && (
            <Card className="border-border-strong bg-elevated space-y-2 text-xs">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <span>
                  Dry-run simulation for <strong>{simResult.ruleName}</strong> (last 24h, non-incident):
                  evaluated <strong>{simResult.eventsEvaluated}</strong> events &bull; Threshold violations:{' '}
                  <strong className="text-fg">{simResult.thresholdViolations}</strong>
                  {simResult.truncated && ' (sample truncated)'}
                </span>
                <button type="button" onClick={() => setSimResult(null)} className="secondary">
                  Dismiss
                </button>
              </div>
              {simResult.sampleDetections?.length > 0 && (
                <div className="space-y-1 pt-2 border-t border-border/60">
                  {simResult.sampleDetections.slice(0, 5).map((sd, idx) => (
                    <div key={idx} className="rounded bg-canvas px-2.5 py-1.5 font-mono text-[11px] flex justify-between gap-2">
                      <span className="truncate">{sd.summary}</span>
                      <span className="text-muted shrink-0">{formatDateTime(sd.detectedAt)}</span>
                    </div>
                  ))}
                </div>
              )}
            </Card>
          )}

          {rulesQuery.isLoading ? (
            <LoadingPanel label="Loading detection rules..." />
          ) : rulesQuery.isError ? (
            <ErrorPanel
              message={(rulesQuery.error as Error).message}
              onRetry={() => void rulesQuery.refetch()}
            />
          ) : (rulesQuery.data?.content ?? []).length === 0 ? (
            <EmptyPanel
              title="No detection rules configured"
              description="Initialize IncidentIQ default production rules to begin automated detection."
            />
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
              {rulesQuery.data!.content
                .filter((r) => !service || !r.serviceId || r.serviceId === service)
                .map((r) => (
                  <Card key={r.id} className="space-y-2.5">
                    <div className="flex items-start justify-between gap-2">
                      <div>
                        <h2 className="text-sm font-semibold">{r.name}</h2>
                        {r.description && <p className="text-xs text-muted mt-0.5">{r.description}</p>}
                      </div>
                      <div className="flex items-center gap-1.5 shrink-0">
                        <SeverityBadge severity={r.severity} />
                        <StatusBadge status={r.status} />
                      </div>
                    </div>

                    <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-border text-xs text-muted">
                      <span className="font-mono text-[11px]">
                        {r.ruleType} &bull; {r.windowSeconds}s window &bull; rev {r.revision}
                      </span>
                      {canManage && (
                        <button
                          disabled={simMut.isPending}
                          type="button"
                          onClick={() => simMut.mutate({ id: r.id, name: r.name })}
                          className="secondary"
                        >
                          <Play className="h-3 w-3 text-fg" aria-hidden="true" />
                          <span>Simulate 24h</span>
                        </button>
                      )}
                    </div>

                    <p className="text-xs text-muted">
                      {r.serviceName || 'All services'} / {r.environment || 'All environments'} /{' '}
                      {r.minimumSamples} min samples / cooldown {r.cooldownSeconds}s
                    </p>

                    {canManage && r.status !== 'ARCHIVED' && <RuleEditor key={r.revision} rule={r} project={projectId} />}
                  </Card>
                ))}
            </div>
          )}
        </div>
      ) : (
        <div className="space-y-4">
          {historyQuery.isLoading ? (
            <LoadingPanel label="Loading detection history..." />
          ) : historyQuery.isError ? (
            <ErrorPanel message={(historyQuery.error as Error).message} />
          ) : (historyQuery.data?.content ?? []).length === 0 ? (
            <EmptyPanel title="No detection episodes recorded" description="Evaluated episodes will appear here." />
          ) : (
            <Card className="p-0 overflow-hidden">
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="border-b border-border bg-elevated/70 text-[11px] font-semibold uppercase text-muted">
                    <tr>
                      <th className="px-4 py-2.5">Rule Type</th>
                      <th className="px-4 py-2.5">Service</th>
                      <th className="px-4 py-2.5">Severity</th>
                      <th className="px-4 py-2.5">State</th>
                      <th className="px-4 py-2.5">Observed / Threshold</th>
                      <th className="px-4 py-2.5">Triggered</th>
                      <th className="px-4 py-2.5">Incident</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-border/80">
                    {historyQuery.data!.content.map((c) => (
                      <tr
                        key={c.id}
                        onClick={() => setSelectedCandidateId(c.id)}
                        className="cursor-pointer hover:bg-elevated/40"
                      >
                        <td className="px-4 py-2.5 font-mono text-[11px]">{c.ruleType}</td>
                        <td className="px-4 py-2.5">{c.serviceName || c.serviceId}</td>
                        <td className="px-4 py-2.5">
                          <SeverityBadge severity={c.severity} />
                        </td>
                        <td className="px-4 py-2.5">
                          <StatusBadge status={c.state} />
                        </td>
                        <td className="px-4 py-2.5 font-mono tabular-nums">
                          {c.observedValue ?? '—'} / {c.thresholdValue ?? '—'}
                        </td>
                        <td className="px-4 py-2.5 tabular-nums text-muted">{formatDateTime(c.triggeredAt)}</td>
                        <td className="px-4 py-2.5" onClick={(e) => e.stopPropagation()}>
                          {c.incidentId ? (
                            <Link
                              to={buildProjectPath(projectId, `incidents/${c.incidentId}`)}
                              className="text-fg underline-offset-2 hover:underline font-mono"
                            >
                              Open incident
                            </Link>
                          ) : (
                            <span className="text-muted">Deduplicated</span>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </Card>
          )}

          {selectedCandidateId && (
            <Card className="space-y-2 text-xs">
              <div className="flex justify-between items-center">
                <h2 className="text-sm font-semibold">Candidate Evidence ({selectedCandidateId})</h2>
                <button type="button" className="secondary" onClick={() => setSelectedCandidateId(null)}>
                  Close
                </button>
              </div>
              {candidateEvidenceQuery.isPending ? (
                <p className="text-muted">Loading candidate evidence...</p>
              ) : (candidateEvidenceQuery.data ?? []).length === 0 ? (
                <p className="text-muted">No sample evidence captured.</p>
              ) : (
                <div className="space-y-1.5">
                  {candidateEvidenceQuery.data!.map((ev) => (
                    <div key={ev.id} className="rounded border border-border bg-canvas p-2.5">
                      <span className="font-mono text-fg font-semibold mr-2">{ev.evidenceType}</span>
                      <span>{ev.sanitizedSummary}</span>
                    </div>
                  ))}
                </div>
              )}
            </Card>
          )}
        </div>
      )}
    </div>
  );
}
