import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { BrainCircuit, Coins, Play, Sparkles } from 'lucide-react';
import { useProject } from '@/context/ProjectContext';
import { analysisApi, incidentApi } from '@/lib/endpoints';
import { ApiError } from '@/lib/apiClient';
import {
  Card,
  MetricCard,
  SeverityBadge,
  StatusBadge,
  formatDateTime,
} from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, LoadingPanel, PageHeader, PaginationBar } from '@/components/ui/DataState';
import { EvidenceDrawer } from '@/shared/components/EvidenceDrawer';
import { HypothesisCard, Job, Report } from '@/features/Investigation';
import { buildProjectPath, useResolvedProjectId } from '@/shared/hooks/useProjectPath';

export function AiInvestigationsPage() {
  const { activeProject } = useProject();
  const projectId = useResolvedProjectId();
  const queryClient = useQueryClient();

  const canManageAi = ['OWNER', 'MAINTAINER'].includes(activeProject?.currentUserRole || '');
  const canAct = activeProject?.currentUserRole !== 'VIEWER';

  const [page, setPage] = useState(0);
  const [selectedIncidentId, setSelectedIncidentId] = useState<string | null>(null);
  const [trackedJobId, setTrackedJobId] = useState('');
  const [activeEvidenceId, setActiveEvidenceId] = useState<string | null>(null);
  const [triggerError, setTriggerError] = useState<string | null>(null);

  const incidentsQuery = useQuery({
    queryKey: ['incidents', projectId, 'ai-hub', page],
    queryFn: () => incidentApi.list(projectId!, { page: String(page), limit: '15' }),
    enabled: Boolean(projectId),
  });

  const aiSettingsQuery = useQuery({
    queryKey: ['project', projectId, 'ai-settings'],
    queryFn: () => analysisApi.getSettings(projectId!),
    enabled: Boolean(projectId) && canManageAi,
  });

  const aiUsageQuery = useQuery({
    queryKey: ['project', projectId, 'ai-usage'],
    queryFn: () => analysisApi.getUsage(projectId!),
    enabled: Boolean(projectId) && canManageAi,
  });

  const activeIncidentId = selectedIncidentId ?? incidentsQuery.data?.content[0]?.id ?? null;
  const activeIncident = incidentsQuery.data?.content.find((i) => i.id === activeIncidentId) ?? null;

  const analysesQuery = useQuery({
    queryKey: ['analyses', projectId, activeIncidentId],
    queryFn: () => analysisApi.list(projectId!, activeIncidentId!),
    enabled: Boolean(projectId && activeIncidentId),
  });

  const latestAnalysis = analysesQuery.data?.content[0] ?? null;

  const evidenceQuery = useQuery({
    queryKey: ['analyses', projectId, activeIncidentId, latestAnalysis?.analysisId, 'evidence'],
    queryFn: () => analysisApi.evidence(projectId!, activeIncidentId!, latestAnalysis!.analysisId),
    enabled: Boolean(projectId && activeIncidentId && latestAnalysis?.analysisId),
  });

  const triggerMut = useMutation({
    mutationFn: (incidentId: string) =>
      analysisApi.trigger(projectId!, incidentId, 'Triggered from AI Investigations Hub'),
    onSuccess: (res) => {
      setTriggerError(null);
      setTrackedJobId(res.jobId);
      void queryClient.invalidateQueries({ queryKey: ['analyses', projectId, activeIncidentId] });
    },
    onError: (err) => setTriggerError(err instanceof ApiError ? err.message : 'Failed to queue investigation'),
  });

  if (!projectId) {
    return <EmptyPanel title="No project selected" description="Select a project first." />;
  }

  return (
    <div className="space-y-5">
      <PageHeader
        title="AI Root Cause Investigations"
        subtitle="Inspect structured RCA hypotheses, verified evidence citations, and project AI token governance"
        actions={
          canManageAi && (
            <Link to={buildProjectPath(projectId, 'settings')} className="secondary">
              Configure AI Provider & Budgets
            </Link>
          )
        }
      />

      {canManageAi && (aiUsageQuery.data || aiSettingsQuery.data) && (
        <div className="grid grid-cols-2 lg:grid-cols-4 gap-3">
          <MetricCard
            label="Completed AI Jobs"
            value={aiUsageQuery.data?.completedJobs ?? 0}
            tone="accent"
            icon={<BrainCircuit className="h-4 w-4 text-fg" aria-hidden="true" />}
            hint={`${aiUsageQuery.data?.failedJobs ?? 0} failed / ${aiUsageQuery.data?.totalJobs ?? 0} total`}
          />
          <MetricCard
            label="Tokens Consumed"
            value={(aiUsageQuery.data?.totalTokens ?? 0).toLocaleString()}
            hint={`Budget: ${(aiSettingsQuery.data?.monthlyTokenBudget ?? 0).toLocaleString()}/mo`}
          />
          <MetricCard
            label="Estimated Spend (USD)"
            value={
              aiUsageQuery.data?.totalEstimatedCostUsd != null
                ? `$${Number(aiUsageQuery.data.totalEstimatedCostUsd).toFixed(4)}`
                : '$0.0000'
            }
            icon={<Coins className="h-4 w-4 text-amber-400" aria-hidden="true" />}
            hint={`Max ${aiSettingsQuery.data?.maxJobsPerDay ?? '—'} jobs/day`}
          />
          <MetricCard
            label="Active Provider"
            value={aiSettingsQuery.data?.preferredProvider || 'DEFAULT'}
            tone={aiSettingsQuery.data?.aiEnabled ? 'success' : 'default'}
            hint={aiSettingsQuery.data?.preferredModel || (aiSettingsQuery.data?.aiEnabled ? 'Enabled' : 'Disabled')}
          />
        </div>
      )}

      {triggerError && <ErrorPanel message={triggerError} />}

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5">
        {/* Incident Picker */}
        <Card className="lg:col-span-5 space-y-3">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-semibold">Project Incidents</h2>
            <span className="text-[11px] text-muted">Select to inspect RCA</span>
          </div>

          {incidentsQuery.isLoading ? (
            <LoadingPanel label="Loading incidents..." />
          ) : incidentsQuery.isError ? (
            <ErrorPanel message={(incidentsQuery.error as Error).message} />
          ) : (incidentsQuery.data?.content ?? []).length === 0 ? (
            <EmptyPanel title="No incidents" description="No incidents found for this project." />
          ) : (
            <>
              <div className="space-y-2">
                {incidentsQuery.data!.content.map((inc) => (
                  <button
                    key={inc.id}
                    type="button"
                    onClick={() => {
                      setSelectedIncidentId(inc.id);
                      setTrackedJobId('');
                    }}
                    className={`w-full text-left rounded-md border p-3 text-xs transition-colors space-y-1 ${
                      inc.id === activeIncidentId
                        ? 'border-border-strong bg-accent'
                        : 'border-border bg-canvas hover:bg-elevated/60'
                    }`}
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className="font-mono font-semibold text-fg">{inc.reference}</span>
                      <div className="flex items-center gap-1.5">
                        <SeverityBadge severity={inc.severity} />
                        <StatusBadge status={inc.status} />
                      </div>
                    </div>
                    <p className="font-medium text-fg line-clamp-1">{inc.title}</p>
                    <p className="text-[11px] text-muted">
                      {inc.serviceName} &bull; {formatDateTime(inc.createdAt)}
                    </p>
                  </button>
                ))}
              </div>
              <PaginationBar
                page={page}
                totalPages={incidentsQuery.data?.totalPages}
                onPageChange={setPage}
              />
            </>
          )}
        </Card>

        {/* RCA Inspector */}
        <Card className="lg:col-span-7 space-y-4">
          {!activeIncident ? (
            <EmptyPanel title="Select an incident" description="Choose an incident on the left to review AI root cause analyses." />
          ) : (
            <>
              <div className="flex flex-wrap items-start justify-between gap-3 border-b border-border pb-3">
                <div>
                  <div className="flex items-center gap-2">
                    <Sparkles className="h-4 w-4 text-fg" aria-hidden="true" />
                    <Link
                      to={buildProjectPath(projectId, `incidents/${activeIncident.id}#analysis`)}
                      className="font-mono text-sm font-bold text-fg hover:underline"
                    >
                      {activeIncident.reference}
                    </Link>
                    <StatusBadge status={activeIncident.status} />
                  </div>
                  <h2 className="text-sm font-semibold mt-1">{activeIncident.title}</h2>
                </div>

                {canAct && (
                  <button
                    type="button"
                    disabled={triggerMut.isPending}
                    onClick={() => triggerMut.mutate(activeIncident.id)}
                    className="primary"
                  >
                    <Play className="h-3.5 w-3.5" aria-hidden="true" />
                    <span>{triggerMut.isPending ? 'Queuing...' : 'Run Investigation'}</span>
                  </button>
                )}
              </div>

              {trackedJobId && (
                <Job
                  project={projectId}
                  incident={activeIncident.id}
                  id={trackedJobId}
                  change={setTrackedJobId}
                />
              )}

              {analysesQuery.isLoading ? (
                <LoadingPanel label="Fetching AI analyses..." />
              ) : analysesQuery.isError ? (
                <ErrorPanel message={(analysesQuery.error as Error).message} />
              ) : !latestAnalysis ? (
                <EmptyPanel
                  title="No AI analysis completed yet"
                  description="Trigger an AI investigation for this incident to analyze logs, timeline events, and RAG knowledge."
                />
              ) : (
                <div className="space-y-4">
                  <div className="rounded border border-border bg-canvas p-3 text-xs space-y-1.5">
                    <div className="flex items-center justify-between gap-2">
                      <StatusBadge status={latestAnalysis.analysisStatus} />
                      <span className="font-mono text-[11px] text-muted">
                        {latestAnalysis.provider} / {latestAnalysis.model}
                      </span>
                    </div>
                    <p className="text-sm text-fg leading-relaxed">{latestAnalysis.summary}</p>
                  </div>

                  <Report result={latestAnalysis} />

                  <div className="space-y-3">
                    {latestAnalysis.hypotheses.map((h) => (
                      <HypothesisCard
                        key={h.hypothesisId}
                        hypothesis={h}
                        evidence={evidenceQuery.data || []}
                        onSelectEvidence={setActiveEvidenceId}
                      />
                    ))}
                  </div>
                </div>
              )}
            </>
          )}
        </Card>
      </div>

      <EvidenceDrawer
        evidenceId={activeEvidenceId}
        evidence={evidenceQuery.data || []}
        onClose={() => setActiveEvidenceId(null)}
      />
    </div>
  );
}
