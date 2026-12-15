import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  AlertTriangle,
  BookOpen,
  CheckCircle2,
  FileSearch,
  GitMerge,
  Link2,
  ShieldAlert,
  UserCheck,
} from 'lucide-react';
import { clsx } from 'clsx';
import { incidentApi, projectApi, analysisApi } from '@/lib/endpoints';
import { ApiError } from '@/lib/apiClient';
import type { AnalysisEvidence, AnalysisHypothesis, AnalysisResult, Incident } from '@/types/api';
import { Card, StatusBadge, formatDateTime } from '@/components/ui/Badges';
import { ConfirmDialog } from '@/shared/components/ConfirmDialog';
import { buildProjectPath } from '@/shared/hooks/useProjectPath';

const SEVERITIES = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'] as const;

export function IncidentTools({
  i,
  canAct,
  manage,
}: {
  i: Incident;
  canAct: boolean;
  manage: boolean;
}) {
  const queryClient = useQueryClient();
  const [selectedAction, setSelectedAction] = useState('');
  const [reason, setReason] = useState('');
  const [evidenceLogId, setEvidenceLogId] = useState('');
  const [evidenceSummary, setEvidenceSummary] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [mergeTargetId, setMergeTargetId] = useState('');
  const [mergeReason, setMergeReason] = useState('');
  const [confirmMergeOpen, setConfirmMergeOpen] = useState(false);
  const [linkTargetId, setLinkTargetId] = useState('');
  const [linkType, setLinkType] = useState<'RELATED_TO' | 'DUPLICATE_OF'>('RELATED_TO');
  const [linkReason, setLinkReason] = useState('');

  useEffect(() => {
    setSelectedAction('');
    setReason('');
    setEvidenceLogId('');
    setEvidenceSummary('');
    setMergeTargetId('');
    setMergeReason('');
    setLinkTargetId('');
    setLinkReason('');
    setError(null);
  }, [i.id, i.projectId]);

  const membersQuery = useQuery({
    queryKey: ['members', i.projectId],
    queryFn: () => projectApi.listMembers(i.projectId),
    enabled: manage,
  });

  const evidenceQuery = useQuery({
    queryKey: ['incidents', i.projectId, i.id, 'evidence'],
    queryFn: () => incidentApi.evidence(i.projectId, i.id),
  });

  const resolutionsQuery = useQuery({
    queryKey: ['incidents', i.projectId, i.id, 'resolutions'],
    queryFn: () => incidentApi.resolutions(i.projectId, i.id),
  });

  const relationshipsQuery = useQuery({
    queryKey: ['incidents', i.projectId, i.id, 'relationships'],
    queryFn: () => incidentApi.relationships(i.projectId, i.id),
  });

  const invalidate = () => {
    setError(null);
    void queryClient.invalidateQueries({ queryKey: ['incidents', i.projectId, i.id] });
    void queryClient.invalidateQueries({ queryKey: ['incidents', i.projectId] });
  };

  const assignOrSeverityMut = useMutation({
    mutationFn: async () => {
      const [verb, id] = selectedAction.split(':');
      if (verb === 'assign') {
        return incidentApi.assign(i.projectId, i.id, id, reason.trim(), i.version);
      }
      if (verb === 'unassign') {
        return incidentApi.unassign(i.projectId, i.id, reason.trim(), i.version);
      }
      if (verb === 'severity') {
        return incidentApi.changeSeverity(i.projectId, i.id, id, reason.trim(), i.version);
      }
      throw new Error('Choose an action');
    },
    onSuccess: () => {
      setSelectedAction('');
      setReason('');
      invalidate();
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Update failed'),
  });

  const attachMut = useMutation({
    mutationFn: () =>
      incidentApi.attachEvidence(i.projectId, i.id, {
        evidenceType: 'LOG_EVENT',
        sourceResourceId: evidenceLogId.trim(),
        summary: evidenceSummary.trim() || undefined,
      }),
    onSuccess: () => {
      setEvidenceLogId('');
      setEvidenceSummary('');
      invalidate();
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Failed to attach log'),
  });

  const linkMut = useMutation({
    mutationFn: () =>
      incidentApi.linkIncidents(i.projectId, i.id, linkTargetId.trim(), linkType, linkReason.trim() || undefined),
    onSuccess: () => {
      setLinkTargetId('');
      setLinkReason('');
      invalidate();
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Failed to link incident'),
  });

  const mergeMut = useMutation({
    mutationFn: () =>
      incidentApi.mergeIncidents(i.projectId, i.id, mergeTargetId.trim(), mergeReason.trim(), i.version),
    onSuccess: () => {
      setConfirmMergeOpen(false);
      setMergeTargetId('');
      setMergeReason('');
      invalidate();
    },
    onError: (err) => {
      setConfirmMergeOpen(false);
      setError(err instanceof ApiError ? err.message : 'Failed to merge incidents');
    },
  });

  return (
    <div className="space-y-4">
      {error && (
        <p role="alert" className="rounded border border-red-500/40 bg-red-500/10 p-2.5 text-xs text-red-300">
          {error}
        </p>
      )}

      {/* Assignment & Severity Metadata Card */}
      <Card className="space-y-3 text-xs">
        <div className="flex items-center justify-between gap-2">
          <span className="font-semibold text-fg flex items-center gap-1.5">
            <UserCheck className="h-3.5 w-3.5 text-fg" aria-hidden="true" />
            Responder & Controls
          </span>
          <Link
            to={buildProjectPath(i.projectId, `logs?serviceId=${i.serviceId}`)}
            className="text-fg underline-offset-2 hover:underline"
          >
            Service Logs
          </Link>
        </div>

        <dl className="grid grid-cols-1 gap-1.5 rounded border border-border bg-canvas p-2.5">
          <div className="flex justify-between gap-2">
            <dt className="text-muted">Assigned Responder</dt>
            <dd className="font-medium text-fg">{i.assignedTo?.displayName || 'Unassigned'}</dd>
          </div>
          <div className="flex justify-between gap-2">
            <dt className="text-muted">Source</dt>
            <dd className="font-mono text-fg">{i.source}</dd>
          </div>
          <div className="flex justify-between gap-2">
            <dt className="text-muted">First Observed</dt>
            <dd className="tabular-nums text-fg">{formatDateTime(i.firstObservedAt || i.createdAt)}</dd>
          </div>
          {i.acknowledgedAt && (
            <div className="flex justify-between gap-2">
              <dt className="text-muted">Acknowledged</dt>
              <dd className="tabular-nums text-fg">{formatDateTime(i.acknowledgedAt)}</dd>
            </div>
          )}
          {i.resolvedAt && (
            <div className="flex justify-between gap-2">
              <dt className="text-muted">Resolved</dt>
              <dd className="tabular-nums text-emerald-400">{formatDateTime(i.resolvedAt)}</dd>
            </div>
          )}
        </dl>

        {canAct && !['RESOLVED', 'MERGED'].includes(i.status) && (
          <form
            className="space-y-2 pt-1"
            onSubmit={(e) => {
              e.preventDefault();
              if (selectedAction && reason.trim()) assignOrSeverityMut.mutate();
            }}
          >
            <select
              className="field text-xs"
              aria-label="Incident change"
              required
              value={selectedAction}
              onChange={(e) => setSelectedAction(e.target.value)}
            >
              <option value="">Change severity or assignment...</option>
              {SEVERITIES.filter((l) => l !== i.severity).map((l) => (
                <option value={`severity:${l}`} key={l}>
                  Severity → {l}
                </option>
              ))}
              {manage &&
                membersQuery.data
                  ?.filter((m) => m.role !== 'VIEWER')
                  .map((m) => (
                    <option key={m.userId} value={`assign:${m.userId}`}>
                      Assign → {m.firstName} {m.lastName} ({m.role})
                    </option>
                  ))}
              {manage && i.assignedTo && <option value="unassign">Unassign current responder</option>}
            </select>
            <div className="flex gap-2">
              <input
                className="field text-xs flex-1"
                aria-label="Reason"
                required
                placeholder="Audit reason..."
                value={reason}
                onChange={(e) => setReason(e.target.value)}
              />
              <button type="submit" disabled={assignOrSeverityMut.isPending} className="secondary">
                Apply
              </button>
            </div>
          </form>
        )}
      </Card>

      {/* Evidence & Resolution History */}
      <Card className="space-y-3 text-xs">
        <h2 className="text-sm font-semibold flex items-center gap-1.5">
          <Link2 className="h-3.5 w-3.5 text-fg" aria-hidden="true" />
          Evidence & Resolution History
        </h2>
        {evidenceQuery.isPending || resolutionsQuery.isPending ? (
          <p className="text-muted">Loading evidence & resolutions...</p>
        ) : (
          <div className="space-y-2 max-h-60 overflow-y-auto">
            {(evidenceQuery.data ?? []).length === 0 && (resolutionsQuery.data ?? []).length === 0 && (
              <p className="text-muted">No evidence items or historical resolutions recorded yet.</p>
            )}
            {(evidenceQuery.data ?? []).map((e) => (
              <div key={e.id} className="rounded border border-border bg-canvas p-2 space-y-1">
                <div className="flex items-center justify-between gap-2">
                  <span className="font-mono text-[10px] text-fg font-semibold">{e.evidenceType}</span>
                  <code className="text-[10px] text-muted">{e.sourceResourceId}</code>
                </div>
                {e.sanitizedSummary && <p className="text-fg">{e.sanitizedSummary}</p>}
              </div>
            ))}
            {(resolutionsQuery.data ?? []).map((r) => (
              <div key={r.id} className="rounded border border-emerald-500/30 bg-emerald-500/5 p-2 space-y-1">
                <div className="flex items-center justify-between gap-2">
                  <span className="text-[11px] font-semibold text-emerald-400">
                    {r.rootCauseStatus || 'RESOLVED'}
                  </span>
                  <span className="text-[10px] text-muted tabular-nums">{formatDateTime(r.resolvedAt)}</span>
                </div>
                <p className="text-fg">{r.resolutionSummary}</p>
              </div>
            ))}
          </div>
        )}

        {canAct && (
          <form
            className="space-y-2 pt-2 border-t border-border/70"
            onSubmit={(e) => {
              e.preventDefault();
              attachMut.mutate();
            }}
          >
            <input
              className="field text-xs font-mono"
              required
              value={evidenceLogId}
              onChange={(e) => setEvidenceLogId(e.target.value)}
              placeholder="Attach Log UUID..."
              aria-label="Log UUID"
            />
            <div className="flex gap-2">
              <input
                value={evidenceSummary}
                onChange={(e) => setEvidenceSummary(e.target.value)}
                className="field text-xs flex-1"
                placeholder="Evidence summary note"
                aria-label="Evidence summary"
              />
              <button type="submit" disabled={attachMut.isPending} className="secondary">
                Attach log
              </button>
            </div>
          </form>
        )}
      </Card>

      {/* Relationships & Merge */}
      {((relationshipsQuery.data ?? []).length > 0 || (manage && !['RESOLVED', 'MERGED'].includes(i.status))) && (
        <Card className="space-y-3 text-xs">
          <h2 className="text-sm font-semibold flex items-center gap-1.5">
            <GitMerge className="h-3.5 w-3.5 text-amber-400" aria-hidden="true" />
            Relationships & Merge
          </h2>
          {(relationshipsQuery.data ?? []).map((rel, idx) => (
            <div key={`${rel.targetIncidentId}-${rel.relationshipType}-${idx}`} className="rounded border border-border bg-canvas p-2 flex justify-between gap-2">
              <span className="font-mono text-[11px]">{rel.relationshipType}</span>
              <Link
                to={buildProjectPath(i.projectId, `incidents/${rel.targetIncidentId}`)}
                className="text-fg underline-offset-2 hover:underline font-mono truncate"
              >
                {rel.targetIncidentId}
              </Link>
            </div>
          ))}
          {canAct && !['RESOLVED', 'MERGED'].includes(i.status) && (
            <form
              className="space-y-2 pt-2 border-t border-border/70"
              onSubmit={(e) => {
                e.preventDefault();
                if (linkTargetId.trim()) linkMut.mutate();
              }}
            >
              <p className="text-[11px] font-semibold text-muted">Link Related or Duplicate Incident</p>
              <div className="flex gap-2">
                <select
                  aria-label="Relationship type"
                  value={linkType}
                  onChange={(e) => setLinkType(e.target.value as 'RELATED_TO' | 'DUPLICATE_OF')}
                  className="field w-auto text-xs"
                >
                  <option value="RELATED_TO">RELATED_TO</option>
                  <option value="DUPLICATE_OF">DUPLICATE_OF</option>
                </select>
                <input
                  className="field text-xs font-mono flex-1"
                  placeholder="Target Incident UUID..."
                  aria-label="Link target incident UUID"
                  value={linkTargetId}
                  onChange={(e) => setLinkTargetId(e.target.value)}
                />
              </div>
              <div className="flex gap-2">
                <input
                  className="field text-xs flex-1"
                  placeholder="Optional relationship note..."
                  aria-label="Relationship reason"
                  value={linkReason}
                  onChange={(e) => setLinkReason(e.target.value)}
                />
                <button type="submit" disabled={linkMut.isPending || !linkTargetId.trim()} className="secondary">
                  Link
                </button>
              </div>
            </form>
          )}
          {manage && !['RESOLVED', 'MERGED'].includes(i.status) && (
            <div className="space-y-2 pt-2 border-t border-border/70">
              <p className="text-[11px] font-semibold text-muted">Merge Into Canonical Incident</p>
              <input
                className="field text-xs font-mono"
                placeholder="Target parent Incident UUID..."
                aria-label="Merge target incident UUID"
                value={mergeTargetId}
                onChange={(e) => setMergeTargetId(e.target.value)}
              />
              <div className="flex gap-2">
                <input
                  className="field text-xs flex-1"
                  placeholder="Merge rationale..."
                  aria-label="Merge reason"
                  value={mergeReason}
                  onChange={(e) => setMergeReason(e.target.value)}
                />
                <button
                  type="button"
                  disabled={!mergeTargetId.trim() || !mergeReason.trim() || mergeMut.isPending}
                  onClick={() => setConfirmMergeOpen(true)}
                  className="secondary"
                >
                  Merge
                </button>
              </div>
            </div>
          )}
        </Card>
      )}

      {i.status === 'RESOLVED' && (
        <PostmortemPanel incident={i.id} project={i.projectId} canAct={canAct} />
      )}

      <ConfirmDialog
        open={confirmMergeOpen}
        title="Merge Incident"
        description={`Merge ${i.reference} into target incident ${mergeTargetId}? This incident will transition to MERGED and cease standalone response tracking.`}
        confirmLabel="Merge Incident"
        pending={mergeMut.isPending}
        onConfirm={() => mergeMut.mutate()}
        onCancel={() => setConfirmMergeOpen(false)}
      />
    </div>
  );
}

function PostmortemPanel({
  project,
  incident,
  canAct,
}: {
  project: string;
  incident: string;
  canAct: boolean;
}) {
  const queryClient = useQueryClient();
  const [summary, setSummary] = useState('');
  const [impactDescription, setImpactDescription] = useState('');
  const [rootCause, setRootCause] = useState('');
  const [lessonsLearned, setLessonsLearned] = useState('');
  const [error, setError] = useState<string | null>(null);

  const q = useQuery({
    queryKey: ['incidents', project, incident, 'postmortem'],
    queryFn: () => incidentApi.getPostmortem(project, incident),
    retry: false,
  });

  useEffect(() => {
    if (q.data) {
      setSummary(q.data.summary || '');
      setImpactDescription(q.data.impactDescription || '');
      setRootCause(q.data.rootCause || '');
      setLessonsLearned(q.data.lessonsLearned || '');
    }
  }, [q.data]);

  const saveMut = useMutation({
    mutationFn: () =>
      incidentApi.savePostmortem(project, incident, {
        ...(q.data || {}),
        summary: summary.trim(),
        impactDescription: impactDescription.trim() || undefined,
        rootCause: rootCause.trim() || undefined,
        lessonsLearned: lessonsLearned.trim() || undefined,
        status: q.data?.status || 'DRAFT',
        expectedVersion: q.data?.version,
      }),
    onSuccess: () => {
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['incidents', project, incident, 'postmortem'] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Failed to save postmortem'),
  });

  const absent = q.error instanceof ApiError && q.error.status === 404;

  return (
    <Card className="space-y-3 text-xs">
      <div className="flex items-center justify-between">
        <h2 className="text-sm font-semibold">Postmortem Report</h2>
        {q.data?.status && <StatusBadge status={q.data.status} />}
      </div>
      {error && <p role="alert" className="text-red-400">{error}</p>}
      {q.isPending ? (
        <p className="text-muted">Loading postmortem...</p>
      ) : q.error && !absent ? (
        <p role="alert" className="text-red-400">{(q.error as Error).message}</p>
      ) : !canAct && !q.data ? (
        <p className="text-muted">No postmortem published yet.</p>
      ) : (
        <form
          className="space-y-2.5"
          onSubmit={(e) => {
            e.preventDefault();
            saveMut.mutate();
          }}
        >
          <label className="block space-y-1 text-muted">
            <span>Executive Summary *</span>
            <textarea
              className="field text-xs"
              required
              readOnly={!canAct}
              rows={2}
              value={summary}
              onChange={(e) => setSummary(e.target.value)}
            />
          </label>
          <label className="block space-y-1 text-muted">
            <span>Impact Description</span>
            <textarea
              className="field text-xs"
              readOnly={!canAct}
              rows={2}
              value={impactDescription}
              onChange={(e) => setImpactDescription(e.target.value)}
            />
          </label>
          <label className="block space-y-1 text-muted">
            <span>Root Cause</span>
            <textarea
              className="field text-xs"
              readOnly={!canAct}
              rows={2}
              value={rootCause}
              onChange={(e) => setRootCause(e.target.value)}
            />
          </label>
          <label className="block space-y-1 text-muted">
            <span>Lessons Learned</span>
            <textarea
              className="field text-xs"
              readOnly={!canAct}
              rows={2}
              value={lessonsLearned}
              onChange={(e) => setLessonsLearned(e.target.value)}
            />
          </label>
          {canAct && (
            <button type="submit" disabled={saveMut.isPending} className="primary">
              {saveMut.isPending ? 'Saving...' : 'Save Postmortem'}
            </button>
          )}
        </form>
      )}
    </Card>
  );
}

export function Job({
  project,
  incident,
  id,
  change,
}: {
  project: string;
  incident: string;
  id: string;
  change: (id: string) => void;
}) {
  const queryClient = useQueryClient();
  const [confirmOp, setConfirmOp] = useState<'retry' | 'cancel' | null>(null);
  const [error, setError] = useState('');

  const jobQuery = useQuery({
    queryKey: ['job', project, incident, id],
    queryFn: () => analysisApi.getJob(project, incident, id),
    refetchInterval: (q) =>
      ['QUEUED', 'RUNNING', 'RETRY_SCHEDULED'].includes(q.state.data?.status || '') ? 3500 : false,
  });

  const status = jobQuery.data?.status;
  useEffect(() => {
    if (status === 'COMPLETED') {
      void queryClient.invalidateQueries({ queryKey: ['analyses', project, incident] });
    }
  }, [queryClient, status, project, incident]);

  const opMut = useMutation({
    mutationFn: async (verb: 'retry' | 'cancel') =>
      verb === 'cancel'
        ? analysisApi.cancelJob(project, incident, id)
        : analysisApi.retryJob(project, incident, id),
    onSuccess: (next) => {
      setConfirmOp(null);
      setError('');
      if (next.jobId) change(next.jobId);
      void jobQuery.refetch();
    },
    onError: (err) => {
      setConfirmOp(null);
      setError(err instanceof Error ? err.message : 'Job action failed');
    },
  });

  return (
    <div
      className="flex flex-wrap items-center justify-between gap-2 rounded-lg border border-border-strong bg-elevated px-3.5 py-2.5 text-xs"
      role="status"
    >
      <div className="flex flex-wrap items-center gap-2">
        <StatusBadge status={jobQuery.isPending ? 'QUEUED' : status || 'UNKNOWN'} />
        <span className="font-mono text-muted">
          {jobQuery.data?.provider || 'AI'} / {jobQuery.data?.model || 'default'}
        </span>
        {(jobQuery.data?.sanitizedErrorSummary || error || (jobQuery.error as Error | null)?.message) && (
          <span className="text-red-300">
            {jobQuery.data?.sanitizedErrorSummary || error || (jobQuery.error as Error).message}
          </span>
        )}
      </div>
      <div className="flex items-center gap-1.5">
        {status === 'FAILED' && (
          <button
            type="button"
            disabled={opMut.isPending}
            className="secondary"
            onClick={() => setConfirmOp('retry')}
          >
            Retry job
          </button>
        )}
        {['QUEUED', 'RETRY_SCHEDULED'].includes(status || '') && (
          <button
            type="button"
            disabled={opMut.isPending}
            className="secondary"
            onClick={() => setConfirmOp('cancel')}
          >
            Cancel job
          </button>
        )}
      </div>

      <ConfirmDialog
        open={confirmOp !== null}
        title={confirmOp === 'cancel' ? 'Cancel AI Investigation?' : 'Retry AI Investigation?'}
        description={
          confirmOp === 'cancel'
            ? 'Cancel the queued AI root cause investigation job?'
            : 'Schedule another execution attempt for this failed AI investigation?'
        }
        confirmLabel={confirmOp === 'cancel' ? 'Cancel Job' : 'Retry Job'}
        variant={confirmOp === 'cancel' ? 'danger' : 'primary'}
        pending={opMut.isPending}
        onConfirm={() => confirmOp && opMut.mutate(confirmOp)}
        onCancel={() => setConfirmOp(null)}
      />
    </div>
  );
}

export function HypothesisCard({
  hypothesis,
  evidence,
  onSelectEvidence,
}: {
  hypothesis: AnalysisHypothesis;
  evidence: AnalysisEvidence[];
  onSelectEvidence?: (evidenceId: string) => void;
}) {
  const confidenceStyle =
    hypothesis.confidence === 'HIGH'
      ? 'bg-emerald-500/15 text-emerald-400 border-emerald-500/40'
      : hypothesis.confidence === 'MEDIUM'
        ? 'bg-amber-500/15 text-amber-400 border-amber-500/40'
        : 'bg-elevated text-muted border-border';

  return (
    <div className="rounded-lg border border-border bg-elevated/40 p-4 space-y-3">
      <div className="flex flex-wrap items-start justify-between gap-2">
        <h3 className="text-sm font-semibold text-fg">
          <span className="font-mono text-muted mr-2">{hypothesis.hypothesisId}</span>
          {hypothesis.title}
        </h3>
        <span className={clsx('rounded border px-2 py-0.5 text-[11px] font-semibold', confidenceStyle)}>
          {hypothesis.confidence} CONFIDENCE
        </span>
      </div>

      <p className="text-xs text-muted leading-relaxed">{hypothesis.description}</p>

      {(hypothesis.evidenceIds.length > 0 ||
        (hypothesis.contradictingEvidenceIds?.length ?? 0) > 0 ||
        hypothesis.historicalKnowledgeIds.length > 0) && (
        <div className="flex flex-wrap items-center gap-1.5">
          {hypothesis.evidenceIds.map((eid) =>
            onSelectEvidence ? (
              <button
                key={eid}
                type="button"
                onClick={() => onSelectEvidence(eid)}
                className="inline-flex items-center gap-1 rounded border border-border-strong bg-canvas px-2 py-0.5 font-mono text-[11px] text-fg hover:bg-accent transition-colors duration-150"
              >
                <FileSearch className="h-3 w-3 text-muted" aria-hidden="true" />
                <span>{eid}</span>
              </button>
            ) : (
              <Citation key={eid} id={eid} evidence={evidence} />
            ),
          )}
          {hypothesis.contradictingEvidenceIds?.map((eid) =>
            onSelectEvidence ? (
              <button
                key={`c-${eid}`}
                type="button"
                onClick={() => onSelectEvidence(eid)}
                className="inline-flex items-center gap-1 rounded border border-amber-500/40 bg-amber-500/10 px-2 py-0.5 font-mono text-[11px] text-amber-300 hover:bg-amber-500/20"
              >
                <AlertTriangle className="h-3 w-3" aria-hidden="true" />
                <span>Contradicts: {eid}</span>
              </button>
            ) : (
              <div key={`c-${eid}`}>
                <span>Contradiction </span>
                <Citation id={eid} evidence={evidence} />
              </div>
            ),
          )}
          {hypothesis.historicalKnowledgeIds.map((kid) => (
            <span
              key={kid}
              className="inline-flex items-center gap-1 rounded border border-emerald-500/30 bg-emerald-500/10 px-2 py-0.5 font-mono text-[11px] text-emerald-300"
            >
              <BookOpen className="h-3 w-3" aria-hidden="true" />
              RAG:{kid}
            </span>
          ))}
        </div>
      )}

      {hypothesis.verificationSteps.length > 0 && (
        <div className="rounded border border-border/80 bg-canvas p-2.5 space-y-1">
          <p className="text-[11px] font-semibold uppercase tracking-wider text-muted flex items-center gap-1">
            <CheckCircle2 className="h-3 w-3 text-emerald-400" aria-hidden="true" />
            Verification Steps
          </p>
          <ul className="list-disc pl-4 text-xs text-muted space-y-0.5">
            {hypothesis.verificationSteps.map((step, idx) => (
              <li key={idx}>{step}</li>
            ))}
          </ul>
        </div>
      )}

      {hypothesis.limitations?.length > 0 && (
        <p className="text-[11px] text-muted">
          <strong>Limitations:</strong> {hypothesis.limitations.join(' • ')}
        </p>
      )}
    </div>
  );
}

export function Report({ result: r }: { result: AnalysisResult }) {
  const leadConfidence = r.hypotheses?.[0]?.confidence;
  return (
    <div className="space-y-3 text-xs">
      <div className="flex flex-wrap items-center justify-between gap-2 text-[11px] text-muted border-b border-border pb-2">
        <div className="flex flex-wrap items-center gap-2">
          <span>Generated {formatDateTime(r.createdAt)}</span>
          {r.promptVersion && <span className="font-mono">&bull; {r.promptVersion}</span>}
        </div>
        <div className="flex flex-wrap items-center gap-1.5">
          {leadConfidence && (
            <span className="rounded border border-border bg-elevated px-2 py-0.5 font-mono text-[10px] font-semibold text-fg">
              CONFIDENCE: {leadConfidence}
            </span>
          )}
          {r.contextTruncated && (
            <span className="rounded border border-amber-500/40 bg-amber-500/10 px-1.5 py-0.5 text-amber-400">
              Limited context window
            </span>
          )}
        </div>
      </div>

      {r.observations?.length > 0 && (
        <div className="space-y-1.5">
          <h3 className="text-[11px] font-semibold uppercase tracking-wider text-muted">
            Verified Supporting Observations
          </h3>
          <ul className="space-y-1.5">
            {r.observations.map((o, j) => (
              <li key={j} className="rounded border border-border bg-canvas px-3 py-2 flex flex-wrap items-center justify-between gap-2">
                <span className="text-fg">{o.description}</span>
                {o.evidenceIds?.length > 0 && (
                  <span className="font-mono text-[11px] text-muted">{o.evidenceIds.join(', ')}</span>
                )}
              </li>
            ))}
          </ul>
        </div>
      )}

      {r.relatedHistoricalIncidents?.length > 0 && (
        <div className="space-y-1.5">
          <h3 className="text-[11px] font-semibold uppercase tracking-wider text-muted">
            Grounded Historical Incidents (RAG)
          </h3>
          {r.relatedHistoricalIncidents.map((h) => (
            <div key={h.reference} className="rounded border border-border bg-canvas p-2.5 space-y-1">
              <div className="flex items-center justify-between gap-2">
                <span className="font-mono font-semibold text-fg">
                  {h.reference}: {h.title}
                </span>
                <StatusBadge status={h.rootCauseStatus} />
              </div>
              <p className="text-muted">{h.relevanceReason}</p>
            </div>
          ))}
        </div>
      )}

      {r.recommendations?.length > 0 && (
        <div className="space-y-1.5">
          <h3 className="text-[11px] font-semibold uppercase tracking-wider text-muted">
            Recommended Next Steps &amp; Verification
          </h3>
          {r.recommendations.map((m, j) => (
            <div key={j} className="rounded border border-border bg-canvas p-2.5 flex items-start justify-between gap-2">
              <span className="text-fg">{m.action}</span>
              <span className="font-mono text-[10px] shrink-0 rounded border border-border px-1.5 py-0.5 text-muted">
                {m.priority} &bull; Risk {m.riskLevel || 'unspecified'}
              </span>
            </div>
          ))}
        </div>
      )}

      {(r.missingEvidence?.length > 0 || r.limitations?.length > 0) && (
        <div className="rounded border border-amber-500/35 bg-amber-500/5 p-3 space-y-1">
          <p className="font-semibold text-amber-400 flex items-center gap-1.5">
            <ShieldAlert className="h-3.5 w-3.5" aria-hidden="true" />
            Missing Evidence &amp; Limitations
          </p>
          {r.missingEvidence?.map((m, idx) => (
            <p key={`me-${idx}`} className="text-muted">
              &bull; Missing: {m}
            </p>
          ))}
          {r.limitations?.map((m, idx) => (
            <p key={`lim-${idx}`} className="text-muted">
              &bull; Limitation: {m}
            </p>
          ))}
        </div>
      )}

      <h3 className="text-[11px] font-semibold uppercase tracking-wider text-muted pt-1">
        Likely Root Cause Hypotheses
      </h3>
    </div>
  );
}

export function Citation({ id, evidence }: { id: string; evidence: AnalysisEvidence[] }) {
  const match = evidence.find((e) => e.evidenceId === id);
  return (
    <details className="p-2 rounded bg-canvas border border-border text-xs">
      <summary className="text-fg font-mono">{id}</summary>
      {match ? (
        <>
          <p className="mt-1">
            {match.type} / {match.summary}
          </p>
          <code className="text-muted">{match.sourceId}</code>
        </>
      ) : (
        <p className="mt-1">Source unavailable in this analysis.</p>
      )}
    </details>
  );
}
