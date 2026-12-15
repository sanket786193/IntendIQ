import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, KeyRound, RefreshCw, Trash2 } from 'lucide-react';
import { clsx } from 'clsx';
import { useProject } from '@/context/ProjectContext';
import { detectionApi, incidentApi, serviceApi } from '@/lib/endpoints';
import { ApiError } from '@/lib/apiClient';
import { Card, SeverityBadge, StatusBadge, formatDateTime } from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, LoadingPanel, PageHeader } from '@/components/ui/DataState';
import { ConfirmDialog } from '@/shared/components/ConfirmDialog';
import { CopyButton } from '@/shared/components/CodeBlock';
import { Connect } from '@/features/Connect';
import { LogExplorerPage } from '@/pages/LogExplorerPage';
import { buildProjectPath, useResolvedProjectId } from '@/shared/hooks/useProjectPath';

type ServiceTab = 'overview' | 'logs' | 'incidents' | 'rules' | 'credentials' | 'settings';

export function ServiceDetailPage() {
  const { serviceId } = useParams<{ serviceId: string }>();
  const { activeProject } = useProject();
  const projectId = useResolvedProjectId();
  const queryClient = useQueryClient();

  const canManage = ['OWNER', 'MAINTAINER'].includes(activeProject?.currentUserRole || '');
  const [tab, setTab] = useState<ServiceTab>('overview');
  const [issuedKey, setIssuedKey] = useState<string | null>(null);
  const [credName, setCredName] = useState('log-shipper');
  const [error, setError] = useState<string | null>(null);
  const [rotateId, setRotateId] = useState<string | null>(null);
  const [revokeId, setRevokeId] = useState<string | null>(null);
  const [confirmStateOp, setConfirmStateOp] = useState<'enable' | 'disable' | 'archive' | null>(null);

  const serviceQuery = useQuery({
    queryKey: ['services', projectId, serviceId],
    queryFn: () => serviceApi.get(projectId!, serviceId!),
    enabled: Boolean(projectId && serviceId),
  });

  const incidentsQuery = useQuery({
    queryKey: ['incidents', projectId, 'by-service', serviceId],
    queryFn: () => incidentApi.list(projectId!, { serviceId: serviceId!, limit: '25' }),
    enabled: Boolean(projectId && serviceId && tab === 'incidents'),
  });

  const rulesQuery = useQuery({
    queryKey: ['rules', projectId],
    queryFn: () => detectionApi.listRules(projectId!),
    enabled: Boolean(projectId && tab === 'rules'),
  });

  const credsQuery = useQuery({
    queryKey: ['services', projectId, serviceId, 'credentials'],
    queryFn: () => serviceApi.listCredentials(projectId!, serviceId!),
    enabled: canManage && Boolean(projectId && serviceId && tab === 'credentials'),
  });

  const createCredMut = useMutation({
    gcTime: 0,
    mutationFn: (idToRotate?: string) =>
      idToRotate
        ? serviceApi.rotateCredential(projectId!, serviceId!, idToRotate, 90)
        : serviceApi.createCredential(projectId!, serviceId!, {
            name: credName.trim() || 'log-shipper',
            expiresInDays: 90,
          }),
    onSuccess: (created) => {
      setRotateId(null);
      setIssuedKey(created.apiKey ?? null);
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['services', projectId, serviceId, 'credentials'] });
    },
    onError: (err) => {
      setRotateId(null);
      setError(err instanceof ApiError ? err.message : 'Credential operation failed');
    },
  });

  const revokeCredMut = useMutation({
    mutationFn: (credId: string) => serviceApi.revokeCredential(projectId!, serviceId!, credId),
    onSuccess: () => {
      setRevokeId(null);
      setIssuedKey(null);
      void queryClient.invalidateQueries({ queryKey: ['services', projectId, serviceId, 'credentials'] });
    },
    onError: (err) => {
      setRevokeId(null);
      setError(err instanceof ApiError ? err.message : 'Revocation failed');
    },
  });

  const [editName, setEditName] = useState('');
  const [editDesc, setEditDesc] = useState('');
  const [editStack, setEditStack] = useState('');
  const [editVersion, setEditVersion] = useState('');

  useEffect(() => {
    setIssuedKey(null);
    setError(null);
    setTab('overview');
  }, [projectId, serviceId]);

  useEffect(() => {
    if (serviceQuery.data) {
      setEditName(serviceQuery.data.name || '');
      setEditDesc(serviceQuery.data.description || '');
      setEditStack(serviceQuery.data.technologyStack || '');
      setEditVersion(serviceQuery.data.serviceVersion || '');
    }
  }, [serviceQuery.data]);

  const updateMut = useMutation({
    mutationFn: () =>
      serviceApi.update(projectId!, serviceId!, {
        name: editName.trim(),
        description: editDesc.trim(),
        technologyStack: editStack.trim(),
        serviceVersion: editVersion.trim(),
      }),
    onSuccess: () => {
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['services', projectId, serviceId] });
      void queryClient.invalidateQueries({ queryKey: ['services', projectId] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Update failed'),
  });

  const stateMut = useMutation({
    mutationFn: (op: 'enable' | 'disable' | 'archive') =>
      op === 'enable'
        ? serviceApi.enable(projectId!, serviceId!)
        : op === 'disable'
          ? serviceApi.disable(projectId!, serviceId!)
          : serviceApi.archive(projectId!, serviceId!),
    onSuccess: () => {
      setConfirmStateOp(null);
      void queryClient.invalidateQueries({ queryKey: ['services', projectId, serviceId] });
      void queryClient.invalidateQueries({ queryKey: ['services', projectId] });
    },
    onError: (err) => {
      setConfirmStateOp(null);
      setError(err instanceof ApiError ? err.message : 'Lifecycle update failed');
    },
  });

  if (!projectId || !serviceId) {
    return <EmptyPanel title="Service not selected" description="Choose a service from Services Directory." />;
  }
  if (serviceQuery.isLoading) return <LoadingPanel label="Loading service details..." />;
  if (serviceQuery.isError) return <ErrorPanel message={(serviceQuery.error as Error).message} />;

  const svc = serviceQuery.data!;
  const tabs: Array<{ id: ServiceTab; label: string }> = [
    { id: 'overview', label: 'Overview & SDK' },
    { id: 'logs', label: 'Logs' },
    { id: 'incidents', label: 'Incidents' },
    { id: 'rules', label: 'Detection Rules' },
    ...(canManage
      ? ([
          { id: 'credentials', label: 'API Credentials' },
          { id: 'settings', label: 'Settings' },
        ] as Array<{ id: ServiceTab; label: string }>)
      : []),
  ];

  return (
    <div className="space-y-5">
      <div className="space-y-2">
        <Link
          to={buildProjectPath(projectId, 'services')}
          className="inline-flex items-center gap-1.5 text-xs text-muted hover:text-fg hover:underline"
        >
          <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
          Back to Services
        </Link>
        <PageHeader
          title={svc.name}
          subtitle={`${svc.environment} • ${svc.technologyStack || 'Monitored Service'}${svc.serviceVersion ? ` • v${svc.serviceVersion}` : ''}`}
          actions={<StatusBadge status={svc.status} />}
        />
      </div>

      {error && <ErrorPanel message={error} />}

      <div className="flex flex-wrap gap-1 border-b border-border pb-2" role="tablist" aria-label="Service tabs">
        {tabs.map((t) => (
          <button
            key={t.id}
            type="button"
            role="tab"
            aria-selected={tab === t.id}
            onClick={() => setTab(t.id)}
            className={clsx(
              'rounded-md px-3 py-1.5 text-xs font-semibold transition-colors duration-150',
              tab === t.id
                ? 'bg-accent text-fg border border-border'
                : 'text-muted hover:text-fg hover:bg-elevated border border-transparent',
            )}
          >
            {t.label}
          </button>
        ))}
      </div>

      {tab === 'overview' && (
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
          <Card className="space-y-2 text-xs">
            <h2 className="text-sm font-semibold">Service Registration</h2>
            <dl className="space-y-1.5">
              <div className="flex justify-between">
                <dt className="text-muted">Slug</dt>
                <dd className="font-mono">{svc.slug}</dd>
              </div>
              <div className="flex justify-between">
                <dt className="text-muted">Environment</dt>
                <dd className="font-mono">{svc.environment}</dd>
              </div>
              <div className="flex justify-between">
                <dt className="text-muted">Stack</dt>
                <dd>{svc.technologyStack || '—'}</dd>
              </div>
              <div className="flex justify-between">
                <dt className="text-muted">Version</dt>
                <dd className="font-mono">{svc.serviceVersion || '—'}</dd>
              </div>
              <div className="flex justify-between">
                <dt className="text-muted">Created</dt>
                <dd className="tabular-nums">{formatDateTime(svc.createdAt)}</dd>
              </div>
            </dl>
            {svc.description && <p className="text-muted pt-2 border-t border-border">{svc.description}</p>}
          </Card>

          <Card className="lg:col-span-2">
            <Connect project={projectId} service={svc.id} secret={issuedKey || undefined} />
          </Card>
        </div>
      )}

      {tab === 'logs' && <LogExplorerPage lockedServiceId={svc.id} />}

      {tab === 'incidents' && (
        <Card className="p-0 overflow-hidden">
          {incidentsQuery.isLoading ? (
            <LoadingPanel label="Loading service incidents..." />
          ) : (incidentsQuery.data?.content ?? []).length === 0 ? (
            <EmptyPanel title="No incidents" description="No incidents recorded for this service yet." />
          ) : (
            <table className="w-full text-left text-xs">
              <thead className="border-b border-border bg-elevated/60 text-muted uppercase">
                <tr>
                  <th className="px-4 py-2.5">Ref</th>
                  <th className="px-4 py-2.5">Severity</th>
                  <th className="px-4 py-2.5">Title</th>
                  <th className="px-4 py-2.5">Status</th>
                  <th className="px-4 py-2.5">Created</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {incidentsQuery.data!.content.map((inc) => (
                  <tr key={inc.id} className="hover:bg-elevated/40">
                    <td className="px-4 py-2.5 font-mono text-fg">
                      <Link to={buildProjectPath(projectId, `incidents/${inc.id}`)} className="hover:underline">
                        {inc.reference}
                      </Link>
                    </td>
                    <td className="px-4 py-2.5">
                      <SeverityBadge severity={inc.severity} />
                    </td>
                    <td className="px-4 py-2.5">{inc.title}</td>
                    <td className="px-4 py-2.5">
                      <StatusBadge status={inc.status} />
                    </td>
                    <td className="px-4 py-2.5 tabular-nums text-muted">{formatDateTime(inc.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </Card>
      )}

      {tab === 'rules' && (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
          {(rulesQuery.data?.content ?? [])
            .filter((r) => !r.serviceId || r.serviceId === svc.id)
            .map((r) => (
              <Card key={r.id} className="space-y-2 text-xs">
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <h3 className="font-semibold text-sm">{r.name}</h3>
                    <p className="text-muted mt-0.5">{r.description}</p>
                  </div>
                  <div className="flex gap-1.5">
                    <SeverityBadge severity={r.severity} />
                    <StatusBadge status={r.status} />
                  </div>
                </div>
                <p className="font-mono text-[11px] text-muted">
                  {r.ruleType} &bull; {r.windowSeconds}s &bull; {r.serviceId ? 'Service-specific' : 'Project-wide'}
                </p>
              </Card>
            ))}
        </div>
      )}

      {tab === 'credentials' && canManage && (
        <Card className="space-y-4">
          {issuedKey && (
            <div className="rounded-lg border border-emerald-500/40 bg-emerald-500/10 p-4 text-xs space-y-2">
              <div className="flex items-center justify-between gap-2">
                <span className="font-semibold text-emerald-300 flex items-center gap-1.5">
                  <KeyRound className="h-4 w-4" aria-hidden="true" /> New Ingestion Key (shown once)
                </span>
                <CopyButton text={issuedKey} label="Copy key" />
              </div>
              <code className="block break-all rounded bg-canvas p-2.5 font-mono text-emerald-300 border border-border">
                {issuedKey}
              </code>
            </div>
          )}

          <form
            className="flex flex-wrap gap-2"
            onSubmit={(e) => {
              e.preventDefault();
              createCredMut.mutate(undefined);
            }}
          >
            <input
              aria-label="Credential label"
              value={credName}
              onChange={(e) => setCredName(e.target.value)}
              className="field w-48 text-xs"
            />
            <button type="submit" disabled={createCredMut.isPending} className="primary">
              Generate Key
            </button>
          </form>

          {(credsQuery.data ?? []).map((c) => (
            <div key={c.credentialId} className="flex flex-wrap items-center justify-between gap-2 rounded border border-border bg-canvas p-3 text-xs">
              <div>
                <div className="flex items-center gap-2">
                  <span className="font-semibold">{c.name}</span>
                  <StatusBadge status={c.status} />
                </div>
                <p className="font-mono text-[11px] text-muted mt-1">
                  {c.maskedKey} &bull; Expires {formatDateTime(c.expiresAt)}
                </p>
              </div>
              {c.status === 'ACTIVE' && (
                <div className="flex gap-1.5">
                  <button type="button" className="secondary" onClick={() => setRotateId(c.credentialId)}>
                    <RefreshCw className="h-3 w-3" aria-hidden="true" /> Rotate
                  </button>
                  <button
                    type="button"
                    aria-label={`Revoke ${c.name}`}
                    className="danger"
                    onClick={() => setRevokeId(c.credentialId)}
                  >
                    <Trash2 className="h-3 w-3" aria-hidden="true" /> Revoke
                  </button>
                </div>
              )}
            </div>
          ))}
        </Card>
      )}

      {tab === 'settings' && canManage && (
        <Card className="space-y-4">
          <h2 className="text-sm font-semibold">Edit Service Configuration</h2>
          <form
            className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs"
            onSubmit={(e) => {
              e.preventDefault();
              updateMut.mutate();
            }}
          >
            <label className="space-y-1 text-muted">
              <span>Service Name</span>
              <input
                className="field"
                required
                value={editName}
                onChange={(e) => setEditName(e.target.value)}
              />
            </label>
            <label className="space-y-1 text-muted">
              <span>Technology Stack</span>
              <input
                className="field"
                value={editStack}
                onChange={(e) => setEditStack(e.target.value)}
              />
            </label>
            <label className="space-y-1 text-muted">
              <span>Version</span>
              <input
                className="field"
                value={editVersion}
                onChange={(e) => setEditVersion(e.target.value)}
              />
            </label>
            <label className="space-y-1 text-muted">
              <span>Description</span>
              <input
                className="field"
                value={editDesc}
                onChange={(e) => setEditDesc(e.target.value)}
              />
            </label>
            <div className="sm:col-span-2 flex flex-wrap gap-2 pt-2">
              <button type="submit" disabled={updateMut.isPending} className="primary">
                Save changes
              </button>
              {svc.status !== 'ARCHIVED' && (
                <>
                  <button
                    type="button"
                    className="secondary"
                    onClick={() => setConfirmStateOp(svc.status === 'ACTIVE' ? 'disable' : 'enable')}
                  >
                    {svc.status === 'ACTIVE' ? 'Disable Service' : 'Enable Service'}
                  </button>
                  <button type="button" className="danger" onClick={() => setConfirmStateOp('archive')}>
                    Archive Service
                  </button>
                </>
              )}
            </div>
          </form>
        </Card>
      )}

      <ConfirmDialog
        open={rotateId !== null}
        title="Rotate API Credential?"
        description="Generates a new key and immediately invalidates the old credential."
        confirmLabel="Rotate Key"
        variant="primary"
        pending={createCredMut.isPending}
        onConfirm={() => rotateId && createCredMut.mutate(rotateId)}
        onCancel={() => setRotateId(null)}
      />
      <ConfirmDialog
        open={revokeId !== null}
        title="Revoke API Credential?"
        description="Log ingestion using this credential will immediately stop."
        confirmLabel="Revoke Key"
        pending={revokeCredMut.isPending}
        onConfirm={() => revokeId && revokeCredMut.mutate(revokeId)}
        onCancel={() => setRevokeId(null)}
      />
      <ConfirmDialog
        open={confirmStateOp !== null}
        title={`${confirmStateOp} ${svc.name}?`}
        description="Update service operational registration state."
        confirmLabel="Confirm"
        variant={confirmStateOp === 'archive' ? 'danger' : 'primary'}
        pending={stateMut.isPending}
        onConfirm={() => confirmStateOp && stateMut.mutate(confirmStateOp)}
        onCancel={() => setConfirmStateOp(null)}
      />
    </div>
  );
}
