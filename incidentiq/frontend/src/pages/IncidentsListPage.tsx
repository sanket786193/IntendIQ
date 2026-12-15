import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link, useSearchParams } from 'react-router-dom';
import { Plus, Search } from 'lucide-react';
import { useProject } from '@/context/ProjectContext';
import { incidentApi, serviceApi } from '@/lib/endpoints';
import { ApiError } from '@/lib/apiClient';
import { Card, SeverityBadge, StatusBadge, formatDateTime } from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, LoadingPanel, PageHeader, PaginationBar } from '@/components/ui/DataState';
import { useDebouncedValue } from '@/shared/hooks/useDebouncedValue';
import { buildProjectPath, useResolvedProjectId } from '@/shared/hooks/useProjectPath';

export function IncidentsListPage() {
  const { activeProject } = useProject();
  const projectId = useResolvedProjectId();
  const queryClient = useQueryClient();
  const [filters, setFilters] = useSearchParams();

  const statusFilter = filters.get('status') || '';
  const severityFilter = filters.get('severity') || '';
  const target = filters.get('serviceId') || '';
  const direction = filters.get('direction') || 'desc';
  const env = filters.get('environment') || '';
  const page = Math.max(0, Number(filters.get('page')) || 0);

  const urlKeyword = filters.get('keyword') || '';
  const [search, setSearch] = useState(urlKeyword);
  const keyword = useDebouncedValue(search, 300);

  useEffect(() => {
    setSearch(urlKeyword);
  }, [urlKeyword]);
  const [showCols, setShowCols] = useState(true);
  const [showCreate, setShowCreate] = useState(false);

  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [serviceId, setServiceId] = useState('');
  const [severity, setSeverity] = useState<'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL'>('HIGH');
  const [formError, setFormError] = useState<string | null>(null);

  const canManage = activeProject?.currentUserRole !== 'VIEWER';

  function updateFilter(key: string, value: string) {
    const next = new URLSearchParams(filters);
    if (key !== 'page') next.delete('page');
    if (value) next.set(key, value);
    else next.delete(key);
    setFilters(next, { replace: true });
  }

  const incidentsQuery = useQuery({
    queryKey: ['incidents', projectId, statusFilter, severityFilter, page, keyword, target, direction, env],
    queryFn: () =>
      incidentApi.list(projectId!, {
        status: statusFilter && statusFilter !== 'REOPENED_ONLY' ? statusFilter : undefined,
        reopenedOnly: statusFilter === 'REOPENED_ONLY' ? 'true' : undefined,
        severity: severityFilter || undefined,
        page: String(page),
        limit: '25',
        keyword: keyword || undefined,
        serviceId: target || undefined,
        sortDirection: direction,
        environment: env || undefined,
      }),
    enabled: Boolean(projectId),
  });

  const servicesQuery = useQuery({
    queryKey: ['services', projectId],
    queryFn: () => serviceApi.list(projectId!),
    enabled: Boolean(projectId),
  });

  const createMutation = useMutation({
    mutationFn: () =>
      incidentApi.create(projectId!, {
        serviceId: serviceId || servicesQuery.data?.content[0]?.id || '',
        title: title.trim(),
        description: description.trim() || undefined,
        severity,
      }),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['incidents', projectId] });
      void queryClient.invalidateQueries({ queryKey: ['dashboard', projectId] });
      setShowCreate(false);
      setTitle('');
      setDescription('');
      setFormError(null);
    },
    onError: (err) => setFormError(err instanceof ApiError ? err.message : 'Failed to create incident'),
  });

  if (!projectId) {
    return <EmptyPanel title="No project selected" description="Select a project first." />;
  }

  return (
    <div className="space-y-4">
      <PageHeader
        title="Production Incidents"
        subtitle="Full state-machine triage, responder assignment & AI root cause investigation"
        actions={
          canManage && (
            <button type="button" onClick={() => setShowCreate((v) => !v)} className="primary">
              <Plus className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Declare Incident</span>
            </button>
          )
        }
      />

      {/* Filter Bar */}
      <Card className="p-3 space-y-3">
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-6 gap-2.5">
          <div className="relative lg:col-span-2">
            <Search className="h-3.5 w-3.5 text-muted absolute left-2.5 top-2.5" aria-hidden="true" />
            <input
              className="field pl-8 text-xs"
              placeholder="Search reference, title or summary..."
              aria-label="Search incidents"
              value={search}
              onChange={(e) => {
                setSearch(e.target.value);
                updateFilter('keyword', e.target.value);
              }}
            />
          </div>

          <select
            aria-label="Filter by status"
            value={statusFilter}
            onChange={(e) => updateFilter('status', e.target.value)}
            className="field text-xs"
          >
            <option value="">All Statuses</option>
            <option value="OPEN">OPEN</option>
            <option value="ACKNOWLEDGED">ACKNOWLEDGED</option>
            <option value="INVESTIGATING">INVESTIGATING</option>
            <option value="MITIGATED">MITIGATED</option>
            <option value="RESOLVED">RESOLVED</option>
            <option value="MERGED">MERGED</option>
            <option value="REOPENED_ONLY">REOPENED ONLY</option>
          </select>

          <select
            aria-label="Filter by severity"
            value={severityFilter}
            onChange={(e) => updateFilter('severity', e.target.value)}
            className="field text-xs"
          >
            <option value="">All Severities</option>
            <option value="CRITICAL">CRITICAL</option>
            <option value="HIGH">HIGH</option>
            <option value="MEDIUM">MEDIUM</option>
            <option value="LOW">LOW</option>
          </select>

          <select
            aria-label="Filter service"
            value={target}
            onChange={(e) => updateFilter('serviceId', e.target.value)}
            className="field text-xs"
          >
            <option value="">All Services</option>
            {(servicesQuery.data?.content ?? []).map((s) => (
              <option key={s.id} value={s.id}>
                {s.name}
              </option>
            ))}
          </select>

          <select
            aria-label="Environment"
            value={env}
            onChange={(e) => updateFilter('environment', e.target.value)}
            className="field text-xs"
          >
            <option value="">All Environments</option>
            <option value="PRODUCTION">PRODUCTION</option>
            <option value="STAGING">STAGING</option>
            <option value="DEVELOPMENT">DEVELOPMENT</option>
          </select>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2 text-xs pt-1 border-t border-border/60">
          <div className="flex flex-wrap items-center gap-3">
            <button
              type="button"
              className="secondary"
              onClick={() => updateFilter('direction', direction === 'desc' ? 'asc' : 'desc')}
            >
              {direction === 'desc' ? 'Sort: Newest first' : 'Sort: Oldest first'}
            </button>
            <label className="inline-flex items-center gap-1.5 text-muted cursor-pointer">
              <input
                type="checkbox"
                checked={showCols}
                onChange={(e) => setShowCols(e.target.checked)}
              />
              <span>Show assignee & activity columns</span>
            </label>
          </div>
          {(statusFilter || severityFilter || target || env || search) && (
            <button
              type="button"
              onClick={() => {
                setSearch('');
                setFilters(new URLSearchParams(), { replace: true });
              }}
              className="text-fg underline underline-offset-2 hover:opacity-80"
            >
              Clear filters
            </button>
          )}
        </div>
      </Card>

      {showCreate && canManage && (
        <Card>
          <h2 className="text-sm font-semibold mb-3">Declare Manual Incident</h2>
          {formError && <ErrorPanel message={formError} />}
          <form
            onSubmit={(e) => {
              e.preventDefault();
              createMutation.mutate();
            }}
            className="grid grid-cols-1 sm:grid-cols-2 gap-3 mt-2"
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
                className="field"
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
                className="field"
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
                className="field"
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
                className="field"
              />
            </div>

            <div className="sm:col-span-2 flex justify-end gap-2">
              <button type="button" onClick={() => setShowCreate(false)} className="secondary">
                Cancel
              </button>
              <button type="submit" disabled={createMutation.isPending} className="primary">
                {createMutation.isPending ? 'Creating...' : 'Create Incident'}
              </button>
            </div>
          </form>
        </Card>
      )}

      {incidentsQuery.isLoading ? (
        <LoadingPanel label="Loading incidents..." />
      ) : incidentsQuery.isError ? (
        <ErrorPanel
          message={(incidentsQuery.error as Error).message}
          onRetry={() => void incidentsQuery.refetch()}
        />
      ) : (incidentsQuery.data?.content ?? []).length === 0 ? (
        <EmptyPanel title="No incidents found" description="No incidents match the selected filters." />
      ) : (
        <>
          <Card className="p-0 overflow-hidden">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="border-b border-border bg-elevated/70 text-[11px] font-semibold uppercase tracking-wider text-muted">
                  <tr>
                    <th className="px-4 py-3">Reference</th>
                    <th className="px-4 py-3">Severity</th>
                    <th className="px-4 py-3">Title</th>
                    <th className="px-4 py-3">Service</th>
                    <th className="px-4 py-3">Status</th>
                    {showCols && (
                      <>
                        <th className="px-4 py-3">Assignee</th>
                        <th className="px-4 py-3">Last Activity</th>
                      </>
                    )}
                    <th className="px-4 py-3">Created</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-border/80">
                  {incidentsQuery.data!.content.map((inc) => (
                    <tr key={inc.id} className="hover:bg-elevated/40 transition-colors">
                      <td className="px-4 py-3 font-mono text-fg whitespace-nowrap">
                        <Link
                          to={buildProjectPath(projectId, `incidents/${inc.id}`)}
                          className="hover:underline font-semibold"
                        >
                          {inc.reference}
                        </Link>
                      </td>
                      <td className="px-4 py-3">
                        <SeverityBadge severity={inc.severity} />
                      </td>
                      <td className="px-4 py-3 font-medium max-w-md truncate">
                        <Link
                          to={buildProjectPath(projectId, `incidents/${inc.id}`)}
                          className="hover:underline text-fg"
                        >
                          {inc.title}
                        </Link>
                      </td>
                      <td className="px-4 py-3 text-muted whitespace-nowrap">
                        {inc.serviceName}{' '}
                        <span className="font-mono text-[10px]">({inc.environment})</span>
                      </td>
                      <td className="px-4 py-3">
                        <StatusBadge status={inc.status} />
                      </td>
                      {showCols && (
                        <>
                          <td className="px-4 py-3 text-muted whitespace-nowrap">
                            {inc.assignedTo?.displayName ?? 'Unassigned'}
                          </td>
                          <td className="px-4 py-3 text-muted whitespace-nowrap tabular-nums">
                            {formatDateTime(inc.lastActivityAt)}
                          </td>
                        </>
                      )}
                      <td className="px-4 py-3 text-muted whitespace-nowrap tabular-nums">
                        {formatDateTime(inc.createdAt)}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </Card>

          <PaginationBar
            page={page}
            totalPages={incidentsQuery.data?.totalPages}
            totalElements={incidentsQuery.data?.totalElements}
            onPageChange={(next) => updateFilter('page', next > 0 ? String(next) : '')}
          />
        </>
      )}
    </div>
  );
}
