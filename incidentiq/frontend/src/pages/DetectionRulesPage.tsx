import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Play, ShieldPlus } from 'lucide-react';
import { useProject } from '@/context/ProjectContext';
import { detectionApi } from '@/lib/endpoints';
import { Card, SeverityBadge, StatusBadge } from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, LoadingPanel } from '@/components/ui/DataState';

export function DetectionRulesPage() {
  const { activeProjectId, activeProject } = useProject();
  const queryClient = useQueryClient();
  const canManage = activeProject?.currentUserRole === 'OWNER' || activeProject?.currentUserRole === 'MAINTAINER';
  const [simResult, setSimResult] = useState<{ ruleName: string; matchedCount: number; wouldTriggerEpisode: boolean } | null>(null);

  const rulesQuery = useQuery({
    queryKey: ['rules', activeProjectId],
    queryFn: () => detectionApi.listRules(activeProjectId!),
    enabled: Boolean(activeProjectId),
  });

  const initMut = useMutation({
    mutationFn: () => detectionApi.initDefaults(activeProjectId!),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['rules', activeProjectId] }),
  });

  const simMut = useMutation({
    mutationFn: async (rule: { id: string; name: string }) => {
      const res = await detectionApi.simulateRule(activeProjectId!, rule.id, 24);
      setSimResult({ ruleName: rule.name, matchedCount: res.matchedCount, wouldTriggerEpisode: res.wouldTriggerEpisode });
    },
  });

  if (!activeProjectId) return <EmptyPanel title="No project selected" description="Select a project first." />;

  return (
    <div className="space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold tracking-tight">Detection Rules & Simulation</h1>
          <p className="text-xs text-muted">Deterministic sliding-window, error-rate, latency-spike & FATAL matchers</p>
        </div>
        {canManage && (
          <button
            type="button"
            onClick={() => initMut.mutate()}
            disabled={initMut.isPending}
            className="inline-flex items-center gap-1.5 rounded bg-blue-600 hover:bg-blue-500 px-3 py-1.5 text-xs font-semibold text-white"
          >
            <ShieldPlus className="h-3.5 w-3.5" /> Initialize Default Rules
          </button>
        )}
      </div>

      {simResult && (
        <div className="rounded-lg border border-blue-500/35 bg-blue-500/10 p-3 text-xs flex items-center justify-between">
          <span>
            Dry-run simulation for <strong>{simResult.ruleName}</strong> (last 24h): matched{' '}
            <strong>{simResult.matchedCount}</strong> events &bull; Would trigger episode:{' '}
            <strong>{simResult.wouldTriggerEpisode ? 'YES' : 'NO'}</strong>
          </span>
          <button type="button" onClick={() => setSimResult(null)} className="text-muted hover:text-fg">
            Dismiss
          </button>
        </div>
      )}

      {rulesQuery.isLoading ? (
        <LoadingPanel label="Loading detection rules..." />
      ) : rulesQuery.isError ? (
        <ErrorPanel message={(rulesQuery.error as Error).message} onRetry={() => void rulesQuery.refetch()} />
      ) : (rulesQuery.data?.content ?? []).length === 0 ? (
        <EmptyPanel
          title="No detection rules configured"
          description="Initialize IncidentIQ default production rules to begin automated detection."
        />
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
          {rulesQuery.data!.content.map((r) => (
            <Card key={r.id} className="space-y-2">
              <div className="flex items-start justify-between gap-2">
                <div>
                  <h2 className="text-sm font-semibold">{r.name}</h2>
                  <p className="text-xs text-muted mt-0.5">{r.description}</p>
                </div>
                <div className="flex items-center gap-1.5">
                  <SeverityBadge severity={r.severity} />
                  <StatusBadge status={r.status} />
                </div>
              </div>
              <div className="flex flex-wrap items-center justify-between gap-2 pt-2 border-t border-border text-xs text-muted">
                <span className="font-mono text-[11px]">
                  {r.ruleType} &bull; {r.windowSeconds}s window &bull; rev {r.revision}
                </span>
                <button
                  type="button"
                  onClick={() => simMut.mutate({ id: r.id, name: r.name })}
                  className="inline-flex items-center gap-1 rounded border border-border bg-elevated px-2.5 py-1 text-xs text-fg hover:bg-surface"
                >
                  <Play className="h-3 w-3 text-blue-400" /> Simulate 24h
                </button>
              </div>
            </Card>
          ))}
        </div>
      )}
    </div>
  );
}
