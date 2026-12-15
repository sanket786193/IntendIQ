import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  BrainCircuit,
  Check,
  Edit3,
  MessageSquare,
  Sparkles,
  ThumbsDown,
  ThumbsUp,
  Trash2,
} from 'lucide-react';
import { useAuth } from '@/context/AuthContext';
import { useProject } from '@/context/ProjectContext';
import { analysisApi, incidentApi } from '@/lib/endpoints';
import { ApiError } from '@/lib/apiClient';
import { Card, SeverityBadge, StatusBadge, formatDateTime } from '@/components/ui/Badges';
import { ErrorPanel, LoadingPanel } from '@/components/ui/DataState';
import { ConfirmDialog } from '@/shared/components/ConfirmDialog';
import { EvidenceDrawer } from '@/shared/components/EvidenceDrawer';
import { HypothesisCard, IncidentTools, Job, Report } from '@/features/Investigation';
import { buildProjectPath, useResolvedProjectId } from '@/shared/hooks/useProjectPath';

type LifecycleAction = 'ack' | 'investigate' | 'mitigate' | 'resolve' | 'reopen';

export function IncidentDetailPage() {
  const { incidentId } = useParams<{ incidentId: string }>();
  const { user } = useAuth();
  const { activeProject } = useProject();
  const projectId = useResolvedProjectId();
  const queryClient = useQueryClient();

  const [actionError, setActionError] = useState<string | null>(null);
  const [commentText, setCommentText] = useState('');
  const [editingCommentId, setEditingCommentId] = useState<string | null>(null);
  const [editingCommentBody, setEditingCommentBody] = useState('');
  const [redactCommentId, setRedactCommentId] = useState<string | null>(null);
  const [resolveNote, setResolveNote] = useState('');
  const [jobId, setJobId] = useState('');
  const [timelinePage, setTimelinePage] = useState(0);
  const [rootCauseConfirmed, setRootCauseConfirmed] = useState(false);
  const [selectedAnalysisIdx, setSelectedAnalysisIdx] = useState(0);
  const [pendingLifecycle, setPendingLifecycle] = useState<LifecycleAction | null>(null);
  const [activeEvidenceId, setActiveEvidenceId] = useState<string | null>(null);

  useEffect(() => {
    setActionError(null);
    setCommentText('');
    setEditingCommentId(null);
    setEditingCommentBody('');
    setRedactCommentId(null);
    setResolveNote('');
    setJobId('');
    setTimelinePage(0);
    setRootCauseConfirmed(false);
    setSelectedAnalysisIdx(0);
    setPendingLifecycle(null);
    setActiveEvidenceId(null);
  }, [projectId, incidentId]);

  const canAct = activeProject?.currentUserRole !== 'VIEWER';
  const canManage = ['OWNER', 'MAINTAINER'].includes(activeProject?.currentUserRole || '');

  const incidentQuery = useQuery({
    queryKey: ['incidents', projectId, incidentId],
    queryFn: () => incidentApi.get(projectId!, incidentId!),
    enabled: Boolean(projectId && incidentId),
  });

  const timelineQuery = useQuery({
    queryKey: ['incidents', projectId, incidentId, 'timeline', timelinePage],
    queryFn: () => incidentApi.timeline(projectId!, incidentId!, timelinePage),
    enabled: Boolean(projectId && incidentId),
  });

  const commentsQuery = useQuery({
    queryKey: ['incidents', projectId, incidentId, 'comments'],
    queryFn: () => incidentApi.comments(projectId!, incidentId!),
    enabled: Boolean(projectId && incidentId),
  });

  const analysesQuery = useQuery({
    queryKey: ['analyses', projectId, incidentId],
    queryFn: () => analysisApi.list(projectId!, incidentId!),
    enabled: Boolean(projectId && incidentId),
  });

  const analyses = analysesQuery.data?.content ?? [];
  const activeAnalysis = analyses[selectedAnalysisIdx] ?? analyses[0] ?? null;

  const evidenceQuery = useQuery({
    queryKey: ['analyses', projectId, incidentId, activeAnalysis?.analysisId, 'evidence'],
    queryFn: () => analysisApi.evidence(projectId!, incidentId!, activeAnalysis!.analysisId),
    enabled: Boolean(projectId && incidentId && activeAnalysis?.analysisId),
  });

  const refreshAll = () => {
    void queryClient.invalidateQueries({ queryKey: ['dashboard', projectId] });
    void queryClient.invalidateQueries({ queryKey: ['incidents', projectId, incidentId] });
    void queryClient.invalidateQueries({ queryKey: ['incidents', projectId] });
    void queryClient.invalidateQueries({ queryKey: ['analyses', projectId, incidentId] });
  };

  const lifecycleMutation = useMutation({
    mutationFn: async (action: LifecycleAction) => {
      const inc = incidentQuery.data!;
      switch (action) {
        case 'ack':
          return incidentApi.acknowledge(projectId!, inc.id, inc.version);
        case 'investigate':
          return incidentApi.investigate(projectId!, inc.id, resolveNote.trim(), '', inc.version);
        case 'mitigate':
          return incidentApi.mitigate(projectId!, inc.id, resolveNote.trim(), inc.version);
        case 'resolve':
          return incidentApi.resolve(projectId!, inc.id, resolveNote.trim(), rootCauseConfirmed, inc.version);
        case 'reopen':
          return incidentApi.reopen(projectId!, inc.id, resolveNote.trim(), inc.version);
      }
    },
    onSuccess: () => {
      setActionError(null);
      setPendingLifecycle(null);
      setResolveNote('');
      setRootCauseConfirmed(false);
      refreshAll();
    },
    onError: (err) => {
      setPendingLifecycle(null);
      setActionError(err instanceof ApiError ? err.message : 'Transition failed');
    },
  });

  const triggerAiMutation = useMutation({
    mutationFn: () => analysisApi.trigger(projectId!, incidentId!, 'Manual analyst investigation trigger'),
    onSuccess: (data) => {
      setJobId(data.jobId);
      setActionError(null);
      refreshAll();
    },
    onError: (err) => setActionError(err instanceof ApiError ? err.message : 'AI trigger failed'),
  });

  const feedbackMutation = useMutation({
    mutationFn: (feedbackType: 'HELPFUL' | 'INCORRECT_HYPOTHESIS') =>
      analysisApi.feedback(projectId!, incidentId!, activeAnalysis!.analysisId, {
        feedbackType,
        rating: feedbackType === 'HELPFUL' ? 5 : 2,
      }),
    onSuccess: refreshAll,
  });

  const addCommentMutation = useMutation({
    mutationFn: () => incidentApi.addComment(projectId!, incidentId!, commentText.trim()),
    onSuccess: () => {
      setCommentText('');
      void queryClient.invalidateQueries({ queryKey: ['incidents', projectId, incidentId, 'comments'] });
    },
  });

  const editCommentMutation = useMutation({
    mutationFn: ({ commentId, version }: { commentId: string; version: number }) =>
      incidentApi.editComment(projectId!, incidentId!, commentId, editingCommentBody.trim(), version),
    onSuccess: () => {
      setEditingCommentId(null);
      setEditingCommentBody('');
      void queryClient.invalidateQueries({ queryKey: ['incidents', projectId, incidentId, 'comments'] });
    },
  });

  const redactCommentMutation = useMutation({
    mutationFn: (commentId: string) => incidentApi.redactComment(projectId!, incidentId!, commentId),
    onSuccess: () => {
      setRedactCommentId(null);
      void queryClient.invalidateQueries({ queryKey: ['incidents', projectId, incidentId, 'comments'] });
    },
  });

  if (!projectId || !incidentId) {
    return <ErrorPanel message="Select a project to inspect this incident." />;
  }
  if (incidentQuery.isLoading) {
    return <LoadingPanel label="Loading incident dossier..." />;
  }
  if (incidentQuery.isError) {
    return (
      <ErrorPanel
        message={(incidentQuery.error as Error).message}
        onRetry={() => void incidentQuery.refetch()}
      />
    );
  }

  const inc = incidentQuery.data!;

  const requestTransition = (op: LifecycleAction) => {
    if (op !== 'ack' && !resolveNote.trim()) {
      setActionError('Enter an action summary note before executing this transition.');
      return;
    }
    setActionError(null);
    if (op === 'ack') {
      lifecycleMutation.mutate('ack');
    } else {
      setPendingLifecycle(op);
    }
  };

  return (
    <div className="space-y-5">
      {/* Header */}
      <div className="space-y-3 pb-4 border-b border-border">
        <Link
          to={buildProjectPath(projectId, 'incidents')}
          className="inline-flex items-center gap-1.5 text-xs text-muted hover:text-fg hover:underline w-fit"
        >
          <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
          Back to Incidents
        </Link>

        <div className="flex flex-col lg:flex-row lg:items-start lg:justify-between gap-4">
          <div className="space-y-1.5 min-w-0">
            <div className="flex flex-wrap items-center gap-2">
              <span className="font-mono text-sm font-bold text-fg">{inc.reference}</span>
              <SeverityBadge severity={inc.severity} />
              <StatusBadge status={inc.status} />
              <span className="text-xs text-muted font-mono">
                {inc.serviceName} &bull; {inc.environment} &bull; v{inc.version}
              </span>
            </div>
            <h1 className="text-xl font-bold">{inc.title}</h1>
            {inc.description && <p className="text-xs text-muted leading-relaxed">{inc.description}</p>}
          </div>

          {canAct && (
            <div className="flex flex-wrap items-center gap-2 shrink-0">
              {inc.status === 'OPEN' && (
                <button
                  type="button"
                  disabled={lifecycleMutation.isPending}
                  onClick={() => requestTransition('ack')}
                  className="secondary"
                >
                  <span className="h-1.5 w-1.5 rounded-full bg-amber-400" aria-hidden="true" />
                  Acknowledge
                </button>
              )}
              {['OPEN', 'ACKNOWLEDGED'].includes(inc.status) && (
                <button
                  type="button"
                  disabled={lifecycleMutation.isPending}
                  onClick={() => requestTransition('investigate')}
                  className="secondary"
                >
                  Start Investigation
                </button>
              )}
              {['ACKNOWLEDGED', 'INVESTIGATING'].includes(inc.status) && (
                <button
                  type="button"
                  disabled={lifecycleMutation.isPending}
                  onClick={() => requestTransition('mitigate')}
                  className="secondary"
                >
                  Mark Mitigated
                </button>
              )}
              {['ACKNOWLEDGED', 'INVESTIGATING', 'MITIGATED'].includes(inc.status) && (
                <button
                  type="button"
                  disabled={lifecycleMutation.isPending}
                  onClick={() => requestTransition('resolve')}
                  className="secondary border-emerald-500/40 text-emerald-400 hover:bg-emerald-500/10"
                >
                  <Check className="h-3.5 w-3.5" aria-hidden="true" />
                  Resolve
                </button>
              )}
              {inc.status === 'RESOLVED' && (
                <button
                  type="button"
                  disabled={lifecycleMutation.isPending}
                  onClick={() => requestTransition('reopen')}
                  className="danger"
                >
                  Reopen
                </button>
              )}
              <button
                type="button"
                onClick={() => triggerAiMutation.mutate()}
                disabled={triggerAiMutation.isPending}
                className="primary"
              >
                <BrainCircuit className="h-3.5 w-3.5" aria-hidden="true" />
                {triggerAiMutation.isPending ? 'Queuing AI...' : 'Trigger AI Investigation'}
              </button>
            </div>
          )}
        </div>
      </div>

      {jobId && <Job id={jobId} project={inc.projectId} incident={inc.id} change={setJobId} />}
      {actionError && <ErrorPanel message={actionError} />}

      {canAct && inc.status !== 'MERGED' && (
        <Card className="p-3 flex flex-col sm:flex-row items-start sm:items-center gap-3">
          <label htmlFor="resolve-note" className="text-xs font-semibold text-muted whitespace-nowrap">
            Action Summary
          </label>
          <input
            id="resolve-note"
            placeholder="Describe investigation, mitigation, resolution or reopening reason..."
            value={resolveNote}
            onChange={(e) => setResolveNote(e.target.value)}
            className="field flex-1 text-xs"
          />
          <label className="inline-flex items-center gap-1.5 text-xs text-muted cursor-pointer whitespace-nowrap">
            <input
              type="checkbox"
              checked={rootCauseConfirmed}
              onChange={(e) => setRootCauseConfirmed(e.target.checked)}
            />
            <span>Root cause confirmed</span>
          </label>
        </Card>
      )}

      {/* Three-part Incident Investigation Workspace */}
      <div className="grid grid-cols-1 xl:grid-cols-12 gap-5">
        {/* Left Section: Metadata, Tools, Evidence, Postmortem */}
        <div className="xl:col-span-4 space-y-4">
          {inc.detection && (
            <Card className="text-xs space-y-1.5">
              <div className="flex items-center justify-between">
                <h2 className="text-sm font-semibold">Detection Trigger</h2>
                <span className="font-mono text-[11px] text-fg">{inc.detection.ruleType}</span>
              </div>
              <p className="text-muted">
                Observed <strong className="text-fg">{inc.detection.observedValue}</strong> / Threshold{' '}
                <strong className="text-fg">{inc.detection.threshold}</strong> over{' '}
                <strong className="text-fg">{inc.detection.windowSeconds}s</strong>
              </p>
              <code className="block break-all text-[11px] text-muted">Rule {inc.detection.ruleId}</code>
            </Card>
          )}

          {(inc.investigationSummary || inc.suspectedCause || inc.mitigationSummary) && (
            <Card className="space-y-2 text-xs">
              <h2 className="text-sm font-semibold">Operational Notes</h2>
              {inc.investigationSummary && (
                <div>
                  <span className="text-muted font-semibold">Investigation: </span>
                  <span>{inc.investigationSummary}</span>
                </div>
              )}
              {inc.suspectedCause && (
                <div>
                  <span className="text-muted font-semibold">Suspected Cause: </span>
                  <span>{inc.suspectedCause}</span>
                </div>
              )}
              {inc.mitigationSummary && (
                <div>
                  <span className="text-muted font-semibold">Mitigation: </span>
                  <span>{inc.mitigationSummary}</span>
                </div>
              )}
            </Card>
          )}

          <IncidentTools i={inc} canAct={canAct} manage={canManage} />
        </div>

        {/* Center Section: Structured AI Investigation & Responder Comments */}
        <div className="xl:col-span-5 space-y-4" id="analysis">
          <Card className="space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="text-sm font-semibold flex items-center gap-2">
                <Sparkles className="h-4 w-4 text-fg" aria-hidden="true" />
                AI Root Cause Analysis
              </h2>
              {analyses.length > 1 && (
                <select
                  aria-label="Select AI analysis revision"
                  value={selectedAnalysisIdx}
                  onChange={(e) => setSelectedAnalysisIdx(Number(e.target.value))}
                  className="field w-auto text-xs"
                >
                  {analyses.map((a, idx) => (
                    <option key={a.analysisId} value={idx}>
                      {formatDateTime(a.createdAt)} ({a.provider})
                    </option>
                  ))}
                </select>
              )}
            </div>

            {(evidenceQuery.error || feedbackMutation.error) && (
              <p role="alert" className="text-xs text-red-400">
                {(evidenceQuery.error as Error)?.message || (feedbackMutation.error as Error)?.message}
              </p>
            )}

            {analysesQuery.isPending ? (
              <p className="text-xs text-muted">Loading investigations...</p>
            ) : analysesQuery.error ? (
              <p role="alert" className="text-xs text-red-400">
                {(analysesQuery.error as Error).message}
              </p>
            ) : !activeAnalysis ? (
              <div className="rounded border border-dashed border-border p-5 text-center text-xs text-muted">
                No completed AI investigation yet. Trigger an AI investigation above to analyze correlated logs
                and historical RAG runbooks.
              </div>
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

                <Report result={activeAnalysis} />

                <div className="space-y-3">
                  {activeAnalysis.hypotheses.map((h) => (
                    <HypothesisCard
                      key={h.hypothesisId}
                      hypothesis={h}
                      evidence={evidenceQuery.data || []}
                      onSelectEvidence={(eid) => setActiveEvidenceId(eid)}
                    />
                  ))}
                </div>

                {canAct && (
                  <div className="flex flex-wrap items-center gap-2 border-t border-border pt-3 text-xs">
                    <span className="text-muted">Feedback for AI calibration:</span>
                    <button
                      type="button"
                      disabled={feedbackMutation.isPending}
                      onClick={() => feedbackMutation.mutate('HELPFUL')}
                      className="inline-flex items-center gap-1 rounded border border-emerald-500/40 px-2.5 py-1 text-emerald-400 hover:bg-emerald-500/15"
                    >
                      <ThumbsUp className="h-3.5 w-3.5" aria-hidden="true" /> Helpful
                    </button>
                    <button
                      type="button"
                      disabled={feedbackMutation.isPending}
                      onClick={() => feedbackMutation.mutate('INCORRECT_HYPOTHESIS')}
                      className="inline-flex items-center gap-1 rounded border border-red-500/40 px-2.5 py-1 text-red-400 hover:bg-red-500/15"
                    >
                      <ThumbsDown className="h-3.5 w-3.5" aria-hidden="true" /> Incorrect
                    </button>
                  </div>
                )}
              </div>
            )}
          </Card>

          {/* Comments */}
          <Card className="space-y-3">
            <h2 className="text-sm font-semibold flex items-center gap-2">
              <MessageSquare className="h-4 w-4 text-fg" aria-hidden="true" />
              Responder Notes
            </h2>
            {commentsQuery.error && (
              <p role="alert" className="text-xs text-red-400">
                {(commentsQuery.error as Error).message}
              </p>
            )}
            <div className="space-y-2">
              {(commentsQuery.data?.content ?? []).length === 0 && (
                <p className="text-xs text-muted">No comments posted yet.</p>
              )}
              {(commentsQuery.data?.content ?? []).map((c) => {
                const isAuthor = c.authorId === user?.id;
                return (
                  <div key={c.id} className="rounded border border-border bg-canvas p-2.5 text-xs space-y-1.5">
                    <div className="flex items-center justify-between gap-2 text-muted">
                      <span className="font-medium text-fg">{c.authorDisplayName ?? c.commentType}</span>
                      <div className="flex items-center gap-2">
                        <span className="tabular-nums">{formatDateTime(c.createdAt)}</span>
                        {!c.redacted && (isAuthor || canManage) && canAct && (
                          <div className="flex items-center gap-1">
                            {isAuthor && (
                              <button
                                type="button"
                                aria-label="Edit comment"
                                onClick={() => {
                                  setEditingCommentId(c.id);
                                  setEditingCommentBody(c.content);
                                }}
                                className="p-0.5 hover:text-fg"
                              >
                                <Edit3 className="h-3 w-3" aria-hidden="true" />
                              </button>
                            )}
                            <button
                              type="button"
                              aria-label="Redact comment"
                              onClick={() => setRedactCommentId(c.id)}
                              className="p-0.5 hover:text-red-400"
                            >
                              <Trash2 className="h-3 w-3" aria-hidden="true" />
                            </button>
                          </div>
                        )}
                      </div>
                    </div>
                    {editingCommentId === c.id ? (
                      <form
                        className="flex gap-2"
                        onSubmit={(e) => {
                          e.preventDefault();
                          editCommentMutation.mutate({ commentId: c.id, version: c.version });
                        }}
                      >
                        <input
                          value={editingCommentBody}
                          onChange={(e) => setEditingCommentBody(e.target.value)}
                          className="field text-xs flex-1"
                        />
                        <button type="submit" className="primary">
                          Save
                        </button>
                        <button type="button" onClick={() => setEditingCommentId(null)} className="secondary">
                          Cancel
                        </button>
                      </form>
                    ) : (
                      <p className={c.redacted ? 'italic text-muted' : 'text-fg'}>{c.content}</p>
                    )}
                  </div>
                );
              })}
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
                  aria-label="Comment content"
                  className="field text-xs flex-1"
                />
                <button type="submit" disabled={addCommentMutation.isPending} className="primary">
                  Post Note
                </button>
              </form>
            )}
          </Card>
        </div>

        {/* Right Section: Audit Timeline */}
        <div className="xl:col-span-3">
          <Card className="space-y-3">
            <div className="flex items-center justify-between gap-2">
              <h2 className="text-sm font-semibold">Audit Timeline</h2>
              <div className="flex gap-1">
                <button
                  type="button"
                  className="secondary px-2 py-1"
                  disabled={timelinePage <= 0}
                  onClick={() => setTimelinePage((p) => p - 1)}
                >
                  Prev
                </button>
                <button
                  type="button"
                  className="secondary px-2 py-1"
                  disabled={!timelineQuery.data?.hasMore}
                  onClick={() => setTimelinePage((p) => p + 1)}
                >
                  Next
                </button>
              </div>
            </div>

            {timelineQuery.isPending ? (
              <p className="text-xs text-muted">Loading events...</p>
            ) : timelineQuery.error ? (
              <p role="alert" className="text-xs text-red-400">
                {(timelineQuery.error as Error).message}
              </p>
            ) : (
              <ol className="space-y-3 border-l border-border pl-3.5">
                {(timelineQuery.data?.content ?? []).map((item) => (
                  <li key={item.id} className="text-xs">
                    <p className="font-mono text-[11px] text-fg font-semibold">
                      {item.eventType} &bull; {item.actorType}{' '}
                      {item.actorType !== 'SYSTEM' && (item.actorDisplayName || item.actorId)}
                    </p>
                    <p className="text-fg mt-0.5">{item.summary}</p>
                    <p className="text-[11px] text-muted mt-0.5 tabular-nums">
                      {formatDateTime(item.occurredAt)}
                    </p>
                  </li>
                ))}
              </ol>
            )}
          </Card>
        </div>
      </div>

      <ConfirmDialog
        open={pendingLifecycle !== null}
        title={
          pendingLifecycle === 'resolve'
            ? 'Resolve Incident?'
            : pendingLifecycle === 'reopen'
              ? 'Reopen Resolved Incident?'
              : pendingLifecycle === 'mitigate'
                ? 'Mark Incident Mitigated?'
                : 'Start Active Investigation?'
        }
        description={`Execute transition "${pendingLifecycle}" on ${inc.reference} with note: "${resolveNote}"`}
        confirmLabel="Confirm Transition"
        variant={pendingLifecycle === 'reopen' ? 'danger' : 'primary'}
        pending={lifecycleMutation.isPending}
        onConfirm={() => pendingLifecycle && lifecycleMutation.mutate(pendingLifecycle)}
        onCancel={() => setPendingLifecycle(null)}
      />

      <ConfirmDialog
        open={redactCommentId !== null}
        title="Redact Responder Note?"
        description="Redacting removes the comment body from display while preserving the audit placeholder. Continue?"
        confirmLabel="Redact Note"
        pending={redactCommentMutation.isPending}
        onConfirm={() => redactCommentId && redactCommentMutation.mutate(redactCommentId)}
        onCancel={() => setRedactCommentId(null)}
      />

      <EvidenceDrawer
        evidenceId={activeEvidenceId}
        evidence={evidenceQuery.data || []}
        onClose={() => setActiveEvidenceId(null)}
      />
    </div>
  );
}
