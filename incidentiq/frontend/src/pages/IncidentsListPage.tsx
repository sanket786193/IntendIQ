import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { Plus } from 'lucide-react';
import { useProject } from '@/context/ProjectContext';
import { incidentApi, serviceApi } from '@/lib/endpoints';
import { Card, SeverityBadge, StatusBadge, formatDateTime } from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, LoadingPanel } from '@/components/ui/DataState';
import { ApiError } from '@/lib/apiClient';

export function IncidentsListPage() {
  const { activeProjectId, activeProject } = useProject();
  const queryClient = useQueryClient();
  const [statusFilter, setStatusFilter] = useState('');
  const [severityFilter, setSeverityFilter] = useState('');
  const [showCreate, setShowCreate] = useState(false);

  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [serviceId, setServiceId] = useState('');
  const [severity, setSeverity] = useState<'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL'>('HIGH');
  const [formError, setFormError] = useState<string | null>(null);

  const canManage = activeProject?.currentUserRole !== 'VIEWER';

  const incidentsQuery = useQuery({
    queryKey: ['incidents', activeProjectId, statusFilter, severityFilter],
    queryFn: () =>
      incidentApi.list(activeProjectId!, {
        status: statusFilter || undefined,
        severity: severityFilter || undefined,
        size: '50',
      }),
    enabled: Boolean(activeProjectId),
  });

  const servicesQuery = useQuery({
    queryKey: ['services', activeProjectId],
    queryFn: () => serviceApi.list(activeProjectId!),
    enabled: Boolean(activeProjectId),
  });

  const createMutation = useMutation({
    mutationFn: () =>
      incidentApi.create(activeProjectId!, {
        serviceId: serviceId || servicesQuery.data?.content[0]?.id || '',
        title,
        description,
        severity,
      }),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['incidents', activeProjectId] });
      setShowCreate(false);
      setTitle('');
      setDescription('');
      setFormError(null);
    },
    onError: (err) => {
      setFormError(err instanceof ApiError ? err.message : 'Failed to create incident');
    },
  });

  if (!activeProjectId) return <EmptyPanel title="No project selected" description="Select a project first." />;

  return (
    <div className="space-y-4">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold tracking-tight">Production Incidents</h1>
          <p className="text-xs text-muted">Full state-machine triage, assignment & AI root-cause investigation</p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <select
            aria-label="Filter by status"
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="rounded-md border border-border bg-surface px-2.5 py-1.5 text-xs"
          >
            <option value="">All Statuses</option>
            <option value="OPEN">OPEN</option>
            <option value="ACKNOWLEDGED">ACKNOWLEDGED</option>
            <option value="INVESTIGATING">INVESTIGATING</option>
            <option value="MITIGATED">MITIGATED</option>
            <option value="RESOLVED">RESOLVED</option>
            <option value="REOPENED">REOPENED</option>
          </select>

          <select
            aria-label="Filter by severity"
            value={severityFilter}
            onChange={(e) => setSeverityFilter(e.target.value)}
            className="rounded-md border border-border bg-surface px-2.5 py-1.5 text-xs"
          >
            <option value="">All Severities</option>
            <option value="CRITICAL">CRITICAL</option>
            <option value="HIGH">HIGH</option>
            <option value="MEDIUM">MEDIUM</option>
            <option value="LOW">LOW</option>
          </select>

          {canManage && (
            <button
              type="button"
              onClick={() => setShowCreate((v) => !v)}
              className="inline-flex items-center gap-1.5 rounded-md bg-blue-600 hover:bg-blue-500 px-3 py-1.5 text-xs font-semibold text-white"
            >
              <Plus className="h-3.5 w-3.5" aria-hidden="true" />
              Declare Incident
            </button>
          )}
        </div>
      </div>

      {showCreate && canManage && (
        <Card>
          <h2 className="text-sm font-semibold mb-3">Declare Manual Incident</h2>
          {formError && (
            <div role="alert" className="mb-3 rounded border border-red-500/40 bg-red-500/10 p-2.5 text-xs text-red-300">
              {formError}
            </div>
          )}
          <form
            onSubmit={(e) => {
              e.preventDefault();
              createMutation.mutate();
            }}
            className="grid grid-cols-1 sm:grid-cols-2 gap-3"
          >
            <div className="sm:col-span-2">
              <label htmlFor="inc-title" className="block text-xs text-muted mb-1">
                Incident Title
              </label>
              <input
                id="inc-title"
                required
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                placeholder="e.g., HikariPool-1 connection starvation in checkout-service"
                className="w-full rounded-md border border-border bg-canvas px-3 py-2 text-sm"
              />
            </div>

            <div>
              <label htmlFor="inc-service" className="block text-xs text-muted mb-1">
                Service
              </label>
              <select
                id="inc-service"
                value={serviceId || servicesQuery.data?.content[0]?.id || ''}
                onChange={(e) => setServiceId(e.target.value)}
                className="w-full rounded-md border border-border bg-canvas px-3 py-2 text-sm"
              >
                {(servicesQuery.data?.content ?? []).map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.name} ({s.environment})
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label htmlFor="inc-severity" className="block text-xs text-muted mb-1">
                Severity
              </label>
              <select
                id="inc-severity"
                value={severity}
                onChange={(e) => setSeverity(e.target.value as 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL')}
                className="w-full rounded-md border border-border bg-canvas px-3 py-2 text-sm"
              >
                <option value="CRITICAL">CRITICAL</option>
                <option value="HIGH">HIGH</option>
                <option value="MEDIUM">MEDIUM</option>
                <option value="LOW">LOW</option>
              </select>
            </div>

            <div className="sm:col-span-2">
              <label htmlFor="inc-desc" className="block text-xs text-muted mb-1">
                Summary / Observed Impact
              </label>
              <textarea
                id="inc-desc"
                rows={2}
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                className="w-full rounded-md border border-border bg-canvas px-3 py-2 text-sm"
              />
            </div>

            <div className="sm:col-span-2 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowCreate(false)}
                className="rounded-md border border-border px-3 py-1.5 text-xs"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={createMutation.isPending}
                className="rounded-md bg-blue-600 hover:bg-blue-500 px-3 py-1.5 text-xs font-semibold text-white"
              >
                {createMutation.isPending ? 'Creating...' : 'Create Incident'}
              </button>
            </div>
          </form>
        </Card>
      )}

      {incidentsQuery.isLoading ? (
        <LoadingPanel label="Loading incidents..." />
      ) : incidentsQuery.isError ? (
        <ErrorPanel message={(incidentsQuery.error as Error).message} onRetry={() => void incidentsQuery.refetch()} />
      ) : (incidentsQuery.data?.content ?? []).length === 0 ? (
        <EmptyPanel title="No incidents found" description="No incidents match the selected filters." />
      ) : (
        <Card className="p-0 overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b border-border bg-elevated/60 text-muted uppercase">
                <tr>
                  <th className="px-4 py-3">Ref</th>
                  <th className="px-4 py-3">Severity</th>
                  <th className="px-4 py-3">Title</th>
                  <th className="px-4 py-3">Service</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3">Assignee</th>
                  <th className="px-4 py-3">Created</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {incidentsQuery.data!.content.map((inc) => (
                  <tr key={inc.id} className="hover:bg-elevated/40">
                    <td className="px-4 py-3 font-mono text-blue-400 whitespace-nowrap">
                      <Link to={`/incidents/${inc.id}`} className="hover:underline">
                        {inc.reference}
                      </Link>
                    </td>
                    <td className="px-4 py-3">
                      <SeverityBadge severity={inc.severity} />
                    </td>
                    <td className="px-4 py-3 font-medium max-w-md truncate">
                      <Link to={`/incidents/${inc.id}`} className="hover:underline">
                        {inc.title}
                      </Link>
                    </td>
                    <td className="px-4 py-3 text-muted">
                      {inc.serviceName} ({inc.environment})
                    </td>
                    <td className="px-4 py-3">
                      <StatusBadge status={inc.status} />
                    </td>
                    <td className="px-4 py-3 text-muted">{inc.assignedTo?.displayName ?? 'Unassigned'}</td>
                    <td className="px-4 py-3 text-muted whitespace-nowrap tabular-nums">{formatDateTime(inc.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      )}
    </div>
  );
}
