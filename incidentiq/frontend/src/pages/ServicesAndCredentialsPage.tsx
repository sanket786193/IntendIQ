import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { KeyRound, Plus, RefreshCw, Trash2 } from 'lucide-react';
import { useProject } from '@/context/ProjectContext';
import { serviceApi } from '@/lib/endpoints';
import { ApiError } from '@/lib/apiClient';
import { Card, StatusBadge, formatDateTime } from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, LoadingPanel, PageHeader } from '@/components/ui/DataState';
import { ConfirmDialog } from '@/shared/components/ConfirmDialog';
import { CopyButton } from '@/shared/components/CodeBlock';
import { Service } from '@/features/Service';
import { buildProjectPath, useResolvedProjectId } from '@/shared/hooks/useProjectPath';

export function ServicesAndCredentialsPage() {
  const { activeProject } = useProject();
  const projectId = useResolvedProjectId();
  const queryClient = useQueryClient();
  const canManage =
    activeProject?.currentUserRole === 'OWNER' || activeProject?.currentUserRole === 'MAINTAINER';

  const [selectedServiceId, setSelectedServiceId] = useState<string | null>(null);
  const [svcName, setSvcName] = useState('');
  const [svcEnv, setSvcEnv] = useState<'PRODUCTION' | 'STAGING' | 'DEVELOPMENT'>('PRODUCTION');
  const [techStack, setTechStack] = useState('');
  const [credName, setCredName] = useState('log-shipper');
  const [issuedKey, setIssuedKey] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [confirmRotateId, setConfirmRotateId] = useState<string | null>(null);
  const [confirmRevokeId, setConfirmRevokeId] = useState<string | null>(null);

  useEffect(() => {
    setSelectedServiceId(null);
    setIssuedKey(null);
    setError(null);
  }, [projectId]);

  const servicesQuery = useQuery({
    queryKey: ['services', projectId],
    queryFn: () => serviceApi.list(projectId!),
    enabled: Boolean(projectId),
  });

  const activeServiceId = selectedServiceId ?? servicesQuery.data?.content[0]?.id ?? null;

  const credsQuery = useQuery({
    queryKey: ['services', projectId, activeServiceId, 'credentials'],
    queryFn: () => serviceApi.listCredentials(projectId!, activeServiceId!),
    enabled: canManage && Boolean(projectId && activeServiceId),
  });

  const createServiceMut = useMutation({
    mutationFn: () =>
      serviceApi.register(projectId!, {
        name: svcName.trim(),
        environment: svcEnv,
        technologyStack: techStack.trim() || undefined,
      }),
    onSuccess: (created) => {
      setIssuedKey(null);
      setSvcName('');
      setTechStack('');
      setError(null);
      setSelectedServiceId(created.id);
      void queryClient.invalidateQueries({ queryKey: ['services', projectId] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Service registration failed'),
  });

  const createCredMut = useMutation({
    gcTime: 0,
    mutationFn: (rotateId?: string) =>
      rotateId
        ? serviceApi.rotateCredential(projectId!, activeServiceId!, rotateId, 90)
        : serviceApi.createCredential(projectId!, activeServiceId!, {
            name: credName.trim() || 'log-shipper',
            expiresInDays: 90,
          }),
    onSuccess: (created) => {
      setConfirmRotateId(null);
      setIssuedKey(created.apiKey ?? null);
      setError(null);
      void queryClient.invalidateQueries({
        queryKey: ['services', projectId, activeServiceId, 'credentials'],
      });
    },
    onError: (err) => {
      setConfirmRotateId(null);
      setError(err instanceof ApiError ? err.message : 'Failed to issue API key');
    },
  });

  const revokeCredMut = useMutation({
    mutationFn: (credId: string) => serviceApi.revokeCredential(projectId!, activeServiceId!, credId),
    onSuccess: () => {
      setConfirmRevokeId(null);
      setIssuedKey(null);
      void queryClient.invalidateQueries({
        queryKey: ['services', projectId, activeServiceId, 'credentials'],
      });
    },
    onError: (err) => {
      setConfirmRevokeId(null);
      setError(err instanceof ApiError ? err.message : 'Failed to revoke key');
    },
  });

  if (!projectId) {
    return <EmptyPanel title="No project selected" description="Select a project first." />;
  }

  return (
    <div className="space-y-5">
      <PageHeader
        title="Services & Ingestion Credentials"
        subtitle="Register monitored microservices and issue HMAC-hashed X-IncidentIQ-API-Key log shippers"
      />

      {error && <ErrorPanel message={error} />}

      {issuedKey && (
        <div className="rounded-lg border border-emerald-500/40 bg-emerald-500/10 p-4 text-xs space-y-2">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="font-semibold text-emerald-300 flex items-center gap-1.5">
              <KeyRound className="h-4 w-4" aria-hidden="true" />
              New Ingestion API Key (shown once — never stored in browser storage)
            </span>
            <div className="flex items-center gap-2">
              <CopyButton text={issuedKey} label="Copy key" />
              <button type="button" onClick={() => setIssuedKey(null)} className="secondary">
                Dismiss
              </button>
            </div>
          </div>
          <code className="block break-all rounded bg-canvas p-2.5 font-mono text-emerald-300 border border-border">
            {issuedKey}
          </code>
        </div>
      )}

      {canManage && (
        <Card>
          <h2 className="text-sm font-semibold mb-3">Register Service</h2>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              createServiceMut.mutate();
            }}
            className="grid grid-cols-1 sm:grid-cols-4 gap-3"
          >
            <input
              required
              aria-label="Service name"
              value={svcName}
              onChange={(e) => setSvcName(e.target.value)}
              placeholder="e.g., billing-worker"
              className="field sm:col-span-2"
            />
            <select
              aria-label="Service environment"
              value={svcEnv}
              onChange={(e) => setSvcEnv(e.target.value as 'PRODUCTION' | 'STAGING' | 'DEVELOPMENT')}
              className="field"
            >
              <option value="PRODUCTION">PRODUCTION</option>
              <option value="STAGING">STAGING</option>
              <option value="DEVELOPMENT">DEVELOPMENT</option>
            </select>
            <div className="flex gap-2">
              <input
                aria-label="Technology stack"
                value={techStack}
                onChange={(e) => setTechStack(e.target.value)}
                placeholder="Java 21 / Spring"
                className="field flex-1"
              />
              <button type="submit" disabled={createServiceMut.isPending} className="primary">
                <Plus className="h-3.5 w-3.5" aria-hidden="true" /> Register
              </button>
            </div>
          </form>
        </Card>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <Card>
          <h2 className="text-sm font-semibold mb-3">Registered Services</h2>
          {servicesQuery.isLoading ? (
            <LoadingPanel label="Loading services..." />
          ) : (servicesQuery.data?.content ?? []).length === 0 ? (
            <EmptyPanel
              title="No services registered"
              description="Register a service above to issue log ingestion API keys."
            />
          ) : (
            <div className="space-y-2">
              {servicesQuery.data!.content.map((s) => (
                <div
                  key={s.id}
                  className={`rounded-md border p-3 transition-colors duration-150 ${
                    s.id === activeServiceId
                      ? 'border-border-strong bg-accent'
                      : 'border-border bg-canvas hover:bg-elevated/60'
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <button
                      type="button"
                      disabled={createCredMut.isPending}
                      onClick={() => {
                        setIssuedKey(null);
                        setSelectedServiceId(s.id);
                      }}
                      className="font-semibold text-sm text-left hover:underline"
                    >
                      {s.name}
                    </button>
                    <div className="flex items-center gap-2">
                      <StatusBadge status={s.status} />
                      <Link to={buildProjectPath(projectId, `services/${s.id}`)} className="text-xs text-fg underline-offset-2 hover:underline">
                        Details
                      </Link>
                    </div>
                  </div>
                  <p className="text-xs text-muted mt-1">
                    {s.environment} &bull; {s.technologyStack ?? 'Service'}
                  </p>
                </div>
              ))}
            </div>
          )}
        </Card>

        <Card>
          <div className="flex flex-wrap items-center justify-between gap-2 mb-3">
            <h2 className="text-sm font-semibold">
              {canManage ? 'Service Details & API Credentials' : 'Service Details'}
            </h2>
            {canManage && activeServiceId && (
              <form
                onSubmit={(e) => {
                  e.preventDefault();
                  createCredMut.mutate(undefined);
                }}
                className="flex gap-2"
              >
                <input
                  aria-label="Credential label"
                  value={credName}
                  onChange={(e) => setCredName(e.target.value)}
                  className="field w-32 text-xs py-1"
                />
                <button type="submit" disabled={createCredMut.isPending} className="primary">
                  Generate Key
                </button>
              </form>
            )}
          </div>

          {servicesQuery.data?.content
            .filter((s) => s.id === activeServiceId)
            .map((s) => (
              <Service key={s.id} s={s} manage={canManage} secret={issuedKey || undefined} />
            ))}

          {!canManage ? null : credsQuery.error ? (
            <ErrorPanel message={(credsQuery.error as Error).message} />
          ) : !activeServiceId ? (
            <EmptyPanel
              title="Select a service"
              description="Choose a service on the left to inspect its API keys."
            />
          ) : credsQuery.isLoading ? (
            <LoadingPanel label="Loading credentials..." />
          ) : (credsQuery.data ?? []).length === 0 ? (
            <EmptyPanel
              title="No API keys yet"
              description="Generate a key to stream telemetry via /api/v1/logs/ingest."
            />
          ) : (
            <div className="space-y-2">
              {credsQuery.data!.map((c) => (
                <div
                  key={c.credentialId}
                  className="flex flex-wrap items-center justify-between gap-2 rounded border border-border bg-canvas p-3 text-xs"
                >
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="font-semibold">{c.name}</span>
                      <StatusBadge status={c.status} />
                    </div>
                    <p className="font-mono text-[11px] text-muted mt-1">
                      Key: {c.maskedKey} &bull; Expires: {formatDateTime(c.expiresAt)}
                    </p>
                  </div>
                  {canManage && c.status === 'ACTIVE' && (
                    <div className="flex items-center gap-1.5">
                      <button
                        type="button"
                        className="secondary"
                        disabled={createCredMut.isPending}
                        onClick={() => setConfirmRotateId(c.credentialId)}
                      >
                        <RefreshCw className="h-3 w-3" aria-hidden="true" />
                        <span>Rotate</span>
                      </button>
                      <button
                        type="button"
                        disabled={revokeCredMut.isPending}
                        onClick={() => setConfirmRevokeId(c.credentialId)}
                        aria-label={`Revoke ${c.name}`}
                        className="rounded border border-red-500/40 p-1.5 text-red-400 hover:bg-red-500/15"
                      >
                        <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                      </button>
                    </div>
                  )}
                </div>
              ))}
            </div>
          )}
        </Card>
      </div>

      <ConfirmDialog
        open={confirmRotateId !== null}
        title="Rotate Service API Key?"
        description="Rotating generates a replacement key and revokes the previous secret immediately. Update your log shippers as soon as you copy the new secret."
        confirmLabel="Rotate Key"
        variant="primary"
        pending={createCredMut.isPending}
        onConfirm={() => confirmRotateId && createCredMut.mutate(confirmRotateId)}
        onCancel={() => setConfirmRotateId(null)}
      />

      <ConfirmDialog
        open={confirmRevokeId !== null}
        title="Revoke Service API Key?"
        description="Revoking disables log ingestion for any application still using this API key."
        confirmLabel="Revoke Key"
        pending={revokeCredMut.isPending}
        onConfirm={() => confirmRevokeId && revokeCredMut.mutate(confirmRevokeId)}
        onCancel={() => setConfirmRevokeId(null)}
      />
    </div>
  );
}
