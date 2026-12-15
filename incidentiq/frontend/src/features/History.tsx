import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { knowledgeApi, projectApi } from '@/lib/endpoints';
import { ApiError } from '@/lib/apiClient';
import { Card, StatusBadge, formatDateTime } from '@/components/ui/Badges';
import { ConfirmDialog } from '@/shared/components/ConfirmDialog';

export function History({
  project,
  jobs = false,
  manage = false,
}: {
  project: string;
  jobs?: boolean;
  manage?: boolean;
}) {
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const [open, setOpen] = useState(false);
  const [confirmJob, setConfirmJob] = useState<{ jobId: string; verb: 'retry' | 'cancel' } | null>(null);
  const [error, setError] = useState<string | null>(null);

  const audit = useQuery({
    queryKey: ['audit', project, page],
    enabled: open && !jobs,
    queryFn: () => projectApi.auditLogs(project, page, 20),
  });

  const queue = useQuery({
    queryKey: ['knowledge', project, 'queue', page],
    enabled: open && jobs,
    queryFn: () => knowledgeApi.listIndexingJobs(project, undefined, page, 20),
    refetchInterval: (q) =>
      q.state.data?.content?.some((j) =>
        ['RUNNING', 'QUEUED', 'RETRY_SCHEDULED'].includes(j.status || ''),
      )
        ? 5000
        : false,
  });

  const jobMut = useMutation({
    mutationFn: ({ jobId, verb }: { jobId: string; verb: 'retry' | 'cancel' }) =>
      verb === 'retry'
        ? knowledgeApi.retryIndexingJob(project, jobId)
        : knowledgeApi.cancelIndexingJob(project, jobId),
    onSuccess: () => {
      setConfirmJob(null);
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['knowledge', project] });
    },
    onError: (err) => {
      setConfirmJob(null);
      setError(err instanceof ApiError ? err.message : 'Job action failed');
    },
  });

  const q = jobs ? queue : audit;

  return (
    <Card>
      <details onToggle={(e) => setOpen(e.currentTarget.open)}>
        <summary className="text-xs font-semibold">
          {jobs ? 'Indexing progress' : 'Project audit history'}
        </summary>
        <div className="space-y-3 mt-3 text-xs">
          {error && <p role="alert" className="text-red-400">{error}</p>}
          {q.isPending ? (
            <p className="text-muted">Loading history...</p>
          ) : q.error ? (
            <p role="alert" className="text-red-400">{(q.error as Error).message}</p>
          ) : !q.data?.content?.length ? (
            <p className="text-muted">No records</p>
          ) : jobs ? (
            <div className="space-y-2">
              {queue.data?.content?.map((j) => (
                <article
                  key={j.jobId}
                  className="flex flex-wrap items-center justify-between gap-2 rounded border border-border bg-canvas px-3 py-2"
                >
                  <div className="flex flex-wrap items-center gap-2">
                    <code className="text-fg">{j.documentId}</code>
                    <StatusBadge status={j.status || 'UNKNOWN'} />
                    <span className="tabular-nums text-muted">
                      {j.indexedChunks ?? 0} of {j.totalChunks ?? 0} chunks
                    </span>
                    {j.sanitizedErrorSummary && (
                      <span className="text-red-400">{j.sanitizedErrorSummary}</span>
                    )}
                  </div>
                  {manage && ['QUEUED', 'RETRY_SCHEDULED', 'FAILED'].includes(j.status || '') && j.jobId && (
                    <button
                      type="button"
                      className="secondary"
                      disabled={jobMut.isPending}
                      onClick={() =>
                        setConfirmJob({
                          jobId: j.jobId!,
                          verb: j.status === 'FAILED' ? 'retry' : 'cancel',
                        })
                      }
                    >
                      {j.status === 'FAILED' ? 'Retry' : 'Cancel'}
                    </button>
                  )}
                </article>
              ))}
            </div>
          ) : (
            <div className="space-y-1.5">
              {audit.data?.content?.map((entry) => (
                <div
                  key={entry.id}
                  className="flex flex-wrap items-center justify-between gap-2 rounded border border-border bg-canvas px-3 py-2"
                >
                  <span>
                    <span className="font-mono font-semibold text-fg mr-2">{entry.action}</span>
                    <StatusBadge status={entry.outcome} />
                  </span>
                  <span className="text-muted tabular-nums">
                    <code>{entry.actingUserId}</code> &bull; {formatDateTime(entry.createdAt)}
                  </span>
                </div>
              ))}
            </div>
          )}

          <div className="toolbar pt-1">
            <button
              type="button"
              className="secondary"
              disabled={page <= 0}
              onClick={() => setPage((p) => p - 1)}
            >
              Previous
            </button>
            <button
              type="button"
              className="secondary"
              disabled={!q.data || q.data.last}
              onClick={() => setPage((p) => p + 1)}
            >
              Next
            </button>
          </div>
        </div>
      </details>

      <ConfirmDialog
        open={confirmJob !== null}
        title={confirmJob?.verb === 'retry' ? 'Retry Indexing Job?' : 'Cancel Indexing Job?'}
        description={
          confirmJob?.verb === 'retry'
            ? 'Re-queue embedding generation for this document.'
            : 'Cancel this pending indexing task.'
        }
        confirmLabel={confirmJob?.verb === 'retry' ? 'Retry Job' : 'Cancel Job'}
        variant={confirmJob?.verb === 'cancel' ? 'danger' : 'primary'}
        pending={jobMut.isPending}
        onConfirm={() => confirmJob && jobMut.mutate(confirmJob)}
        onCancel={() => setConfirmJob(null)}
      />
    </Card>
  );
}
