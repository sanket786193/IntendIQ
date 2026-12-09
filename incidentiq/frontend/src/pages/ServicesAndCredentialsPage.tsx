import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { KeyRound, Plus, Trash2 } from 'lucide-react';
import { useProject } from '@/context/ProjectContext';
import { serviceApi } from '@/lib/endpoints';
import { Card, StatusBadge, formatDateTime } from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, LoadingPanel } from '@/components/ui/DataState';
import { ApiError } from '@/lib/apiClient';

export function ServicesAndCredentialsPage() {
  const { activeProjectId, activeProject } = useProject();
  const queryClient = useQueryClient();
  const canManage = activeProject?.currentUserRole === 'OWNER' || activeProject?.currentUserRole === 'MAINTAINER';

  const [selectedServiceId, setSelectedServiceId] = useState<string | null>(null);
  const [svcName, setSvcName] = useState('');
  const [svcEnv, setSvcEnv] = useState<'PRODUCTION' | 'STAGING' | 'DEVELOPMENT'>('PRODUCTION');
  const [credName, setCredName] = useState('log-shipper');
  const [issuedKey, setIssuedKey] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const servicesQuery = useQuery({
    queryKey: ['services', activeProjectId],
    queryFn: () => serviceApi.list(activeProjectId!),
    enabled: Boolean(activeProjectId),
  });

  const activeServiceId = selectedServiceId ?? servicesQuery.data?.content[0]?.id ?? null;

  const credsQuery = useQuery({
    queryKey: ['services', activeProjectId, activeServiceId, 'credentials'],
    queryFn: () => serviceApi.listCredentials(activeProjectId!, activeServiceId!),
    enabled: Boolean(activeProjectId && activeServiceId),
  });

  const createServiceMut = useMutation({
    mutationFn: () =>
      serviceApi.register(activeProjectId!, {
        name: svcName,
        environment: svcEnv,
        technologyStack: 'Java 21 / Spring Boot',
        serviceVersion: '1.0.0',
      }),
    onSuccess: (created) => {
      setSvcName('');
      setError(null);
      setSelectedServiceId(created.id);
      void queryClient.invalidateQueries({ queryKey: ['services', activeProjectId] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Service registration failed'),
  });

  const createCredMut = useMutation({
    mutationFn: () => serviceApi.createCredential(activeProjectId!, activeServiceId!, { name: credName, expiresInDays: 90 }),
    onSuccess: (created) => {
      setIssuedKey(created.apiKey ?? null);
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['services', activeProjectId, activeServiceId, 'credentials'] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Failed to issue API key'),
  });

  const revokeCredMut = useMutation({
    mutationFn: (credId: string) => serviceApi.revokeCredential(activeProjectId!, activeServiceId!, credId),
    onSuccess: () =>
      void queryClient.invalidateQueries({ queryKey: ['services', activeProjectId, activeServiceId, 'credentials'] }),
  });

  if (!activeProjectId) return <EmptyPanel title="No project selected" description="Select a project first." />;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-xl font-bold tracking-tight">Services & Ingestion Credentials</h1>
        <p className="text-xs text-muted">Register monitored microservices and manage HMAC-hashed X-IncidentIQ-API-Key shippers</p>
      </div>

      {error && <ErrorPanel message={error} />}

      {issuedKey && (
        <div className="rounded-lg border border-emerald-500/40 bg-emerald-500/10 p-4 text-xs space-y-2">
          <div className="flex items-center justify-between">
            <span className="font-semibold text-emerald-300 flex items-center gap-1.5">
              <KeyRound className="h-4 w-4" /> New Ingestion API Key (shown once)
            </span>
            <button type="button" onClick={() => setIssuedKey(null)} className="text-muted hover:text-fg">
              Dismiss
            </button>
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
            className="flex flex-col sm:flex-row gap-3"
          >
            <input
              required
              aria-label="Service name"
              value={svcName}
              onChange={(e) => setSvcName(e.target.value)}
              placeholder="e.g., billing-worker"
              className="flex-1 rounded border border-border bg-canvas px-3 py-1.5 text-sm"
            />
            <select
              aria-label="Service environment"
              value={svcEnv}
              onChange={(e) => setSvcEnv(e.target.value as 'PRODUCTION' | 'STAGING' | 'DEVELOPMENT')}
              className="rounded border border-border bg-canvas px-3 py-1.5 text-sm"
            >
              <option value="PRODUCTION">PRODUCTION</option>
              <option value="STAGING">STAGING</option>
              <option value="DEVELOPMENT">DEVELOPMENT</option>
            </select>
            <button
              type="submit"
              disabled={createServiceMut.isPending}
              className="inline-flex items-center gap-1.5 rounded bg-blue-600 hover:bg-blue-500 px-3 py-1.5 text-xs font-semibold text-white"
            >
              <Plus className="h-3.5 w-3.5" /> Register
            </button>
          </form>
        </Card>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <Card>
          <h2 className="text-sm font-semibold mb-3">Registered Services</h2>
          {servicesQuery.isLoading ? (
            <LoadingPanel label="Loading services..." />
          ) : (servicesQuery.data?.content ?? []).length === 0 ? (
            <EmptyPanel title="No services registered" description="Register a service above to issue log API keys." />
          ) : (
            <div className="space-y-2">
              {servicesQuery.data!.content.map((s) => (
                <button
                  key={s.id}
                  type="button"
                  onClick={() => setSelectedServiceId(s.id)}
                  className={`w-full text-left rounded-md border p-3 transition-colors ${
                    s.id === activeServiceId
                      ? 'border-blue-500/60 bg-blue-500/10'
                      : 'border-border bg-canvas hover:bg-elevated/40'
                  }`}
                >
                  <div className="flex items-center justify-between">
                    <span className="font-semibold text-sm">{s.name}</span>
                    <StatusBadge status={s.status} />
                  </div>
                  <p className="text-xs text-muted mt-1">
                    {s.environment} &bull; {s.technologyStack ?? 'Service'}
                  </p>
                </button>
              ))}
            </div>
          )}
        </Card>

        <Card>
          <div className="flex items-center justify-between mb-3">
            <h2 className="text-sm font-semibold">Service API Credentials</h2>
            {canManage && activeServiceId && (
              <form
                onSubmit={(e) => {
                  e.preventDefault();
                  createCredMut.mutate();
                }}
                className="flex gap-2"
              >
                <input
                  aria-label="Credential label"
                  value={credName}
                  onChange={(e) => setCredName(e.target.value)}
                  className="w-32 rounded border border-border bg-canvas px-2 py-1 text-xs"
                />
                <button
                  type="submit"
                  className="rounded bg-blue-600 hover:bg-blue-500 px-2.5 py-1 text-xs font-semibold text-white"
                >
                  Generate Key
                </button>
              </form>
            )}
          </div>

          {!activeServiceId ? (
            <EmptyPanel title="Select a service" description="Choose a service on the left to inspect its API keys." />
          ) : credsQuery.isLoading ? (
            <LoadingPanel label="Loading credentials..." />
          ) : (credsQuery.data ?? []).length === 0 ? (
            <EmptyPanel title="No API keys yet" description="Generate a key to stream telemetry via /api/v1/logs/ingest." />
          ) : (
            <div className="space-y-2">
              {credsQuery.data!.map((c) => (
                <div key={c.id} className="flex items-center justify-between rounded border border-border bg-canvas p-3 text-xs">
                  <div>
                    <div className="flex items-center gap-2">
                      <span className="font-semibold">{c.name}</span>
                      <StatusBadge status={c.status} />
                    </div>
                    <p className="font-mono text-[11px] text-muted mt-1">
                      Prefix: {c.keyPrefix}*** &bull; Expires: {formatDateTime(c.expiresAt)}
                    </p>
                  </div>
                  {canManage && c.status === 'ACTIVE' && (
                    <button
                      type="button"
                      onClick={() => revokeCredMut.mutate(c.id)}
                      aria-label={`Revoke ${c.name}`}
                      className="rounded border border-red-500/40 p-1.5 text-red-400 hover:bg-red-500/15"
                    >
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  )}
                </div>
              ))}
            </div>
          )}
        </Card>
      </div>
    </div>
  );
}
