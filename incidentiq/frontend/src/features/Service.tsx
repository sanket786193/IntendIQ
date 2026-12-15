import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { serviceApi } from '@/lib/endpoints';
import { ApiError } from '@/lib/apiClient';
import type { MonitoredService } from '@/types/api';
import { ConfirmDialog } from '@/shared/components/ConfirmDialog';
import { Connect } from './Connect';
import { buildProjectPath } from '@/shared/hooks/useProjectPath';

export function Service({
  s,
  manage,
  secret,
}: {
  s: MonitoredService;
  manage: boolean;
  secret?: string;
}) {
  const queryClient = useQueryClient();
  const [name, setName] = useState(s.name);
  const [description, setDescription] = useState(s.description || '');
  const [technologyStack, setTechnologyStack] = useState(s.technologyStack || '');
  const [serviceVersion, setServiceVersion] = useState(s.serviceVersion || '');
  const [error, setError] = useState<string | null>(null);
  const [savedMsg, setSavedMsg] = useState<string | null>(null);
  const [pendingStateOp, setPendingStateOp] = useState<'enable' | 'disable' | 'archive' | null>(null);

  const invalidate = () => {
    void queryClient.invalidateQueries({ queryKey: ['services', s.projectId] });
  };

  const updateMut = useMutation({
    mutationFn: () =>
      serviceApi.update(s.projectId, s.id, {
        name: name.trim(),
        description: description.trim() || undefined,
        technologyStack: technologyStack.trim() || undefined,
        serviceVersion: serviceVersion.trim() || undefined,
      }),
    onSuccess: () => {
      setError(null);
      setSavedMsg('Service updated');
      invalidate();
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Update failed'),
  });

  const stateMut = useMutation({
    mutationFn: (op: 'enable' | 'disable' | 'archive') =>
      op === 'enable'
        ? serviceApi.enable(s.projectId, s.id)
        : op === 'disable'
          ? serviceApi.disable(s.projectId, s.id)
          : serviceApi.archive(s.projectId, s.id),
    onSuccess: () => {
      setPendingStateOp(null);
      setError(null);
      invalidate();
    },
    onError: (err) => {
      setPendingStateOp(null);
      setError(err instanceof ApiError ? err.message : 'Status change failed');
    },
  });

  return (
    <section className="space-y-3 border-b border-border pb-4 mb-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h3 className="text-sm font-semibold">
          <Link to={buildProjectPath(s.projectId, `services/${s.id}`)} className="text-fg hover:underline">
            {s.name}
          </Link>{' '}
          <span className="font-mono text-xs text-muted">/ {s.environment}</span>
        </h3>
        <Link to={buildProjectPath(s.projectId, `services/${s.id}`)} className="secondary">
          Open Service Workspace
        </Link>
      </div>

      <div className="toolbar text-xs text-muted">
        <span>{s.status}</span>
        {s.technologyStack && <span>&bull; {s.technologyStack}</span>}
        {s.serviceVersion && <span>&bull; v{s.serviceVersion}</span>}
        <Link className="text-fg underline-offset-2 hover:underline" to={buildProjectPath(s.projectId, `logs?serviceId=${s.id}`)}>
          Logs
        </Link>
        <Link className="text-fg underline-offset-2 hover:underline" to={buildProjectPath(s.projectId, `incidents?serviceId=${s.id}`)}>
          Incidents
        </Link>
        <Link
          className="text-fg underline-offset-2 hover:underline"
          to={buildProjectPath(s.projectId, `detection-rules?serviceId=${s.id}`)}
        >
          Detection rules
        </Link>
      </div>

      {error && <p role="alert" className="text-xs text-red-400">{error}</p>}
      {savedMsg && <p role="status" className="text-xs text-emerald-400">{savedMsg}</p>}

      {manage && s.status !== 'ARCHIVED' && (
        <details className="rounded border border-border bg-canvas p-3">
          <summary className="text-xs font-semibold">Service settings</summary>
          <form
            className="grid grid-cols-1 sm:grid-cols-2 gap-3 py-3 text-xs"
            onSubmit={(e) => {
              e.preventDefault();
              updateMut.mutate();
            }}
          >
            <label className="space-y-1 text-muted">
              <span>Name</span>
              <input className="field text-xs" required value={name} onChange={(e) => setName(e.target.value)} />
            </label>
            <label className="space-y-1 text-muted">
              <span>Technology stack</span>
              <input
                className="field text-xs"
                value={technologyStack}
                onChange={(e) => setTechnologyStack(e.target.value)}
              />
            </label>
            <label className="space-y-1 text-muted">
              <span>Service version</span>
              <input
                className="field text-xs"
                value={serviceVersion}
                onChange={(e) => setServiceVersion(e.target.value)}
              />
            </label>
            <label className="space-y-1 text-muted">
              <span>Description</span>
              <input
                className="field text-xs"
                value={description}
                onChange={(e) => setDescription(e.target.value)}
              />
            </label>
            <div className="sm:col-span-2 flex flex-wrap items-center gap-2">
              <button type="submit" className="primary" disabled={updateMut.isPending}>
                Save service
              </button>
              <button
                type="button"
                className="secondary capitalize"
                disabled={stateMut.isPending}
                onClick={() => setPendingStateOp(s.status === 'ACTIVE' ? 'disable' : 'enable')}
              >
                {s.status === 'ACTIVE' ? 'Disable' : 'Enable'}
              </button>
              <button
                type="button"
                className="danger capitalize"
                disabled={stateMut.isPending}
                onClick={() => setPendingStateOp('archive')}
              >
                Archive
              </button>
            </div>
          </form>
        </details>
      )}

      <details className="rounded border border-border bg-canvas p-3">
        <summary className="text-xs font-semibold">Integration examples</summary>
        <div className="pt-3">
          <Connect project={s.projectId} service={s.id} secret={secret} />
        </div>
      </details>

      <ConfirmDialog
        open={pendingStateOp !== null}
        title={`${pendingStateOp === 'archive' ? 'Archive' : pendingStateOp === 'disable' ? 'Disable' : 'Enable'} ${s.name}?`}
        description={
          pendingStateOp === 'archive'
            ? 'Archiving stops ingestion and preserves historical incidents read-only.'
            : pendingStateOp === 'disable'
              ? 'Disabling pauses new log ingestion until re-enabled.'
              : 'Re-enabling allows log shippers using active credentials to ingest events.'
        }
        confirmLabel="Confirm"
        variant={pendingStateOp === 'archive' ? 'danger' : 'primary'}
        pending={stateMut.isPending}
        onConfirm={() => pendingStateOp && stateMut.mutate(pendingStateOp)}
        onCancel={() => setPendingStateOp(null)}
      />
    </section>
  );
}
