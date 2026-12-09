import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, BrainCircuit, Check, MessageSquare, Sparkles, ThumbsDown, ThumbsUp } from 'lucide-react';
import { useProject } from '@/context/ProjectContext';
import { analysisApi, incidentApi } from '@/lib/endpoints';
import { Card, SeverityBadge, StatusBadge, formatDateTime } from '@/components/ui/Badges';
import { ErrorPanel, LoadingPanel } from '@/components/ui/DataState';
import { ApiError } from '@/lib/apiClient';

export function IncidentDetailPage() {
  const { incidentId } = useParams<{ incidentId: string }>();
  const { activeProjectId, activeProject } = useProject();
  const queryClient = useQueryClient();

  const [actionError, setActionError] = useState<string | null>(null);
  const [commentText, setCommentText] = useState('');
  const [resolveNote, setResolveNote] = useState('Root cause mitigated and verified.');
  const [selectedAnalysisIdx, setSelectedAnalysisIdx] = useState(0);

  const canAct = activeProject?.currentUserRole !== 'VIEWER';

  const incidentQuery = useQuery({
    queryKey: ['incidents', activeProjectId, incidentId],
    queryFn: () => incidentApi.get(activeProjectId!, incidentId!),
    enabled: Boolean(activeProjectId && incidentId),
  });

  const timelineQuery = useQuery({
    queryKey: ['incidents', activeProjectId, incidentId, 'timeline'],
    queryFn: () => incidentApi.timeline(activeProjectId!, incidentId!),
    enabled: Boolean(activeProjectId && incidentId),
  });

  const commentsQuery = useQuery({
    queryKey: ['incidents', activeProjectId, incidentId, 'comments'],
    queryFn: () => incidentApi.comments(activeProjectId!, incidentId!),
    enabled: Boolean(activeProjectId && incidentId),
  });

  const analysesQuery = useQuery({
    queryKey: ['analyses', activeProjectId, incidentId],
    queryFn: () => analysisApi.list(activeProjectId!, incidentId!),
    enabled: Boolean(activeProjectId && incidentId),
  });

  const analyses = analysesQuery.data?.content ?? [];
  const activeAnalysis = analyses[selectedAnalysisIdx] ?? analyses[0] ?? null;

  const evidenceQuery = useQuery({
    queryKey: ['analyses', activeProjectId, incidentId, activeAnalysis?.analysisId, 'evidence'],
    queryFn: () => analysisApi.evidence(activeProjectId!, incidentId!, activeAnalysis!.analysisId),
    enabled: Boolean(activeProjectId && incidentId && activeAnalysis?.analysisId),
  });

  const refreshAll = () => {
    void queryClient.invalidateQueries({ queryKey: ['incidents', activeProjectId, incidentId] });
    void queryClient.invalidateQueries({ queryKey: ['analyses', activeProjectId, incidentId] });
  };

  const lifecycleMutation = useMutation({
    mutationFn: async (action: 'ack' | 'investigate' | 'mitigate' | 'resolve' | 'reopen') => {
      const inc = incidentQuery.data!;
      switch (action) {
        case 'ack':
          return incidentApi.acknowledge(activeProjectId!, inc.id, inc.version);
        case 'investigate':
          return incidentApi.investigate(activeProjectId!, inc.id, 'Investigating telemetry & RAG citations', 'Pending', inc.version);
        case 'mitigate':
          return incidentApi.mitigate(activeProjectId!, inc.id, 'Mitigation rollout active', inc.version);
        case 'resolve':
          return incidentApi.resolve(activeProjectId!, inc.id, resolveNote, true, inc.version);
        case 'reopen':
          return incidentApi.reopen(activeProjectId!, inc.id, 'Regression observed', inc.version);
      }
    },
    onSuccess: () => {
      setActionError(null);
      refreshAll();
    },
    onError: (err) => setActionError(err instanceof ApiError ? err.message : 'Transition failed'),
  });

  const triggerAiMutation = useMutation({
    mutationFn: () => analysisApi.trigger(activeProjectId!, incidentId!, 'Manual analyst investigation trigger'),
    onSuccess: () => {
      setActionError(null);
      refreshAll();
    },
    onError: (err) => setActionError(err instanceof ApiError ? err.message : 'AI trigger failed'),
  });

  const feedbackMutation = useMutation({
    mutationFn: (feedbackType: 'HELPFUL' | 'INCORRECT_HYPOTHESIS') =>
      analysisApi.feedback(activeProjectId!, incidentId!, activeAnalysis!.analysisId, {
        feedbackType,
        rating: feedbackType === 'HELPFUL' ? 5 : 2,
        comments: feedbackType === 'HELPFUL' ? 'Verified against production evidence' : 'Needs deeper log context',
      }),
    onSuccess: refreshAll,
  });

  const addCommentMutation = useMutation({
    mutationFn: () => incidentApi.addComment(activeProjectId!, incidentId!, commentText),
    onSuccess: () => {
      setCommentText('');
      void queryClient.invalidateQueries({ queryKey: ['incidents', activeProjectId, incidentId, 'comments'] });
    },
  });

  if (incidentQuery.isLoading) return <LoadingPanel label="Loading incident dossier..." />;
  if (incidentQuery.isError) return <ErrorPanel message={(incidentQuery.error as Error).message} />;
  const inc = incidentQuery.data!;

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-3">
        <Link to="/incidents" className="inline-flex items-center gap-1.5 text-xs text-blue-400 hover:underline w-fit">
          <ArrowLeft className="h-3.5 w-3.5" />
          Back to Incidents
        </Link>

        <div className="flex flex-col lg:flex-row lg:items-center lg:justify-between gap-4">
          <div>
            <div className="flex flex-wrap items-center gap-2 mb-1">
              <span className="font-mono text-sm font-bold text-blue-400">{inc.reference}</span>
              <SeverityBadge severity={inc.severity} />
              <StatusBadge status={inc.status} />
              <span className="text-xs text-muted">
                {inc.serviceName} &bull; {inc.environment} &bull; v{inc.version}
              </span>
            </div>
            <h1 className="text-xl font-bold">{inc.title}</h1>
            {inc.description && <p className="mt-1 text-sm text-muted">{inc.description}</p>}
          </div>

          {canAct && (
            <div className="flex flex-wrap gap-2">
              {inc.status === 'OPEN' && (
                <button
                  type="button"
                  onClick={() => lifecycleMutation.mutate('ack')}
                  className="rounded-md bg-amber-600 hover:bg-amber-500 px-3 py-1.5 text-xs font-semibold text-white"
                >
                  Acknowledge
                </button>
              )}
              {['OPEN', 'ACKNOWLEDGED', 'REOPENED'].includes(inc.status) && (
                <button
                  type="button"
                  onClick={() => lifecycleMutation.mutate('investigate')}
                  className="rounded-md border border-border bg-elevated hover:bg-surface px-3 py-1.5 text-xs font-semibold"
                >
                  Start Investigation
                </button>
              )}
              {['ACKNOWLEDGED', 'INVESTIGATING', 'REOPENED'].includes(inc.status) && (
                <button
                  type="button"
                  onClick={() => lifecycleMutation.mutate('mitigate')}
                  className="rounded-md bg-cyan-600 hover:bg-cyan-500 px-3 py-1.5 text-xs font-semibold text-white"
                >
                  Mark Mitigated
                </button>
              )}
              {['ACKNOWLEDGED', 'INVESTIGATING', 'MITIGATED', 'REOPENED'].includes(inc.status) && (
                <button
                  type="button"
                  onClick={() => lifecycleMutation.mutate('resolve')}
                  className="inline-flex items-center gap-1 rounded-md bg-emerald-600 hover:bg-emerald-500 px-3 py-1.5 text-xs font-semibold text-white"
                >
                  <Check className="h-3.5 w-3.5" />
                  Resolve
                </button>
              )}
              {inc.status === 'RESOLVED' && (
                <button
                  type="button"
                  onClick={() => lifecycleMutation.mutate('reopen')}
                  className="rounded-md bg-red-600 hover:bg-red-500 px-3 py-1.5 text-xs font-semibold text-white"
                >
                  Reopen
                </button>
              )}
              <button
                type="button"
                onClick={() => triggerAiMutation.mutate()}
                disabled={triggerAiMutation.isPending}
                className="inline-flex items-center gap-1.5 rounded-md bg-violet-600 hover:bg-violet-500 px-3 py-1.5 text-xs font-semibold text-white"
              >
                <BrainCircuit className="h-3.5 w-3.5" />
                {triggerAiMutation.isPending ? 'Queuing AI...' : 'Trigger AI Investigation'}
              </button>
            </div>
          )}
        </div>
      </div>

      {actionError && <ErrorPanel message={actionError} />}

      {canAct && ['ACKNOWLEDGED', 'INVESTIGATING', 'MITIGATED', 'REOPENED'].includes(inc.status) && (
        <Card className="p-3 flex flex-col sm:flex-row items-center gap-3">
          <label htmlFor="resolve-note" className="text-xs text-muted whitespace-nowrap">
            Resolution Summary:
          </label>
          <input
            id="resolve-note"
            value={resolveNote}
            onChange={(e) => setResolveNote(e.target.value)}
            className="flex-1 rounded border border-border bg-canvas px-3 py-1.5 text-xs"
          />
        </Card>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-5">
        {/* AI Root Cause & RAG Citations */}
        <div className="lg:col-span-2 space-y-4">
          <Card>
            <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
              <h2 className="text-sm font-semibold flex items-center gap-2">
                <Sparkles className="h-4 w-4 text-violet-400" aria-hidden="true" />
                AI Root Cause Analysis & Grounded RAG Citations
              </h2>
              {analyses.length > 1 && (
                <select
                  aria-label="Select AI analysis revision"
                  value={selectedAnalysisIdx}
                  onChange={(e) => setSelectedAnalysisIdx(Number(e.target.value))}
                  className="rounded border border-border bg-canvas px-2 py-1 text-xs"
                >
                  {analyses.map((a, idx) => (
                    <option key={a.analysisId} value={idx}>
                      {formatDateTime(a.createdAt)} ({a.provider})
                    </option>
                  ))}
                </select>
              )}
            </div>

            {!activeAnalysis ? (
              <p className="text-xs text-muted py-4">
                No completed AI investigation yet. Trigger an AI investigation above to analyze correlated logs, metrics, and RAG runbooks.
              </p>
            ) : (
              <div className="space-y-4">
                <div className="rounded-md border border-border bg-canvas p-3 text-xs space-y-1.5">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <StatusBadge status={activeAnalysis.analysisStatus} />
                    <span className="font-mono text-[11px] text-muted">
                      {activeAnalysis.provider} / {activeAnalysis.model}
                    </span>
                  </div>
                  <p className="text-sm text-fg leading-relaxed">{activeAnalysis.summary}</p>
                </div>

                {activeAnalysis.hypotheses.map((h) => (
                  <div key={h.hypothesisId} className="rounded-md border border-border bg-elevated/40 p-3.5 space-y-2">
                    <div className="flex items-center justify-between gap-2">
                      <h3 className="text-sm font-semibold">
                        <span className="font-mono text-violet-400 mr-2">{h.hypothesisId}</span>
                        {h.title}
                      </h3>
                      <span className="rounded bg-blue-500/15 px-2 py-0.5 text-[11px] font-semibold text-blue-400">
                        {h.confidence} CONFIDENCE
                      </span>
                    </div>
                    <p className="text-xs text-muted">{h.description}</p>

                    <div className="flex flex-wrap gap-1.5 pt-1">
                      {h.evidenceIds.map((eid) => (
                        <span
                          key={eid}
                          className="rounded border border-blue-500/30 bg-blue-500/10 px-1.5 py-0.5 font-mono text-[11px] text-blue-300"
                        >
                          {eid}
                        </span>
                      ))}
                      {h.historicalKnowledgeIds.map((kid) => (
                        <span
                          key={kid}
                          className="rounded border border-emerald-500/30 bg-emerald-500/10 px-1.5 py-0.5 font-mono text-[11px] text-emerald-300"
                        >
                          RAG:{kid}
                        </span>
                      ))}
                    </div>

                    {h.verificationSteps.length > 0 && (
                      <ul className="list-disc pl-4 text-xs text-muted space-y-0.5">
                        {h.verificationSteps.map((step, i) => (
                          <li key={i}>{step}</li>
                        ))}
                      </ul>
                    )}
                  </div>
                ))}

                {(evidenceQuery.data ?? []).length > 0 && (
                  <div className="border-t border-border pt-3">
                    <p className="text-xs font-semibold text-muted mb-2">Verified Evidence Registry</p>
                    <div className="space-y-1.5 max-h-48 overflow-y-auto">
                      {evidenceQuery.data!.map((ev) => (
                        <div key={ev.evidenceIdentifier} className="rounded border border-border bg-canvas px-2.5 py-1.5 text-xs">
                          <span className="font-mono text-blue-400 mr-2">{ev.evidenceIdentifier}</span>
                          <span className="text-muted">[{ev.evidenceType}] </span>
                          <span>{ev.sanitizedSummary}</span>
                        </div>
                      ))}
                    </div>
                  </div>
                )}

                {canAct && (
                  <div className="flex items-center gap-2 border-t border-border pt-3 text-xs">
                    <span className="text-muted">Rate this investigation:</span>
                    <button
                      type="button"
                      onClick={() => feedbackMutation.mutate('HELPFUL')}
                      className="inline-flex items-center gap-1 rounded border border-emerald-500/40 px-2.5 py-1 text-emerald-400 hover:bg-emerald-500/15"
                    >
                      <ThumbsUp className="h-3.5 w-3.5" /> Helpful
                    </button>
                    <button
                      type="button"
                      onClick={() => feedbackMutation.mutate('INCORRECT_HYPOTHESIS')}
                      className="inline-flex items-center gap-1 rounded border border-red-500/40 px-2.5 py-1 text-red-400 hover:bg-red-500/15"
                    >
                      <ThumbsDown className="h-3.5 w-3.5" /> Incorrect
                    </button>
                  </div>
                )}
              </div>
            )}
          </Card>

          {/* Comments */}
          <Card>
            <h2 className="text-sm font-semibold flex items-center gap-2 mb-3">
              <MessageSquare className="h-4 w-4 text-blue-400" aria-hidden="true" />
              Responder Notes
            </h2>
            <div className="space-y-2 mb-3">
              {(commentsQuery.data?.content ?? []).map((c) => (
                <div key={c.id} className="rounded border border-border bg-canvas p-2.5 text-xs">
                  <div className="flex justify-between text-muted mb-1">
                    <span className="font-medium text-fg">{c.authorDisplayName ?? c.commentType}</span>
                    <span>{formatDateTime(c.createdAt)}</span>
                  </div>
                  <p>{c.content}</p>
                </div>
              ))}
            </div>
            {canAct && (
              <form
                onSubmit={(e) => {
                  e.preventDefault();
                  if (commentText.trim()) addCommentMutation.mutate();
                }}
                className="flex gap-2"
              >
                <input
                  value={commentText}
                  onChange={(e) => setCommentText(e.target.value)}
                  placeholder="Add triage note or hypothesis observation..."
                  className="flex-1 rounded border border-border bg-canvas px-3 py-1.5 text-xs"
                />
                <button
                  type="submit"
                  className="rounded bg-blue-600 hover:bg-blue-500 px-3 py-1.5 text-xs font-semibold text-white"
                >
                  Post Note
                </button>
              </form>
            )}
          </Card>
        </div>

        {/* Timeline */}
        <Card className="h-fit">
          <h2 className="text-sm font-semibold mb-3">Incident Audit Timeline</h2>
          <ol className="space-y-3 border-l border-border pl-3">
            {(timelineQuery.data?.content ?? []).map((item) => (
              <li key={item.id} className="text-xs">
                <p className="font-mono text-[11px] text-blue-400">{item.eventType}</p>
                <p className="text-fg mt-0.5">{item.summary}</p>
                <p className="text-[11px] text-muted mt-0.5">{formatDateTime(item.occurredAt)}</p>
              </li>
            ))}
          </ol>
        </Card>
      </div>
    </div>
  );
}
