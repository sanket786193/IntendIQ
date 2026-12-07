import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Search, X } from 'lucide-react';
import { useProject } from '@/context/ProjectContext';
import { logApi, serviceApi } from '@/lib/endpoints';
import { Card, LogLevelBadge, formatDateTime } from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, LoadingPanel } from '@/components/ui/DataState';

export function LogExplorerPage() {
  const { activeProjectId } = useProject();
  const [serviceId, setServiceId] = useState('');
  const [level, setLevel] = useState('');
  const [environment, setEnvironment] = useState('');
  const [keyword, setKeyword] = useState('');
  const [traceId, setTraceId] = useState('');
  const [cursor, setCursor] = useState<string | undefined>(undefined);
  const [selectedLogId, setSelectedLogId] = useState<string | null>(null);

  const servicesQuery = useQuery({
    queryKey: ['services', activeProjectId],
    queryFn: () => serviceApi.list(activeProjectId!),
    enabled: Boolean(activeProjectId),
  });

  const logsQuery = useQuery({
    queryKey: ['logs', activeProjectId, serviceId, level, environment, keyword, traceId, cursor],
    queryFn: () =>
      logApi.search(activeProjectId!, {
        serviceId: serviceId || undefined,
        level: level || undefined,
        environment: environment || undefined,
        messageKeyword: keyword || undefined,
        traceId: traceId || undefined,
        cursor,
        limit: '50',
      }),
    enabled: Boolean(activeProjectId),
  });

  const logDetailQuery = useQuery({
    queryKey: ['logs', activeProjectId, 'detail', selectedLogId],
    queryFn: () => logApi.detail(activeProjectId!, selectedLogId!),
    enabled: Boolean(activeProjectId && selectedLogId),
  });

  if (!activeProjectId) return <EmptyPanel title="No project selected" description="Select a project to explore logs." />;

  return (
    <div className="space-y-4">
      <div>
        <h1 className="text-xl font-bold tracking-tight">Production Log Explorer</h1>
        <p className="text-xs text-muted">Keyset cursor search over sanitized telemetry, trace IDs & exceptions</p>
      </div>

      <Card>
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3">
          <select
            aria-label="Filter logs by service"
            value={serviceId}
            onChange={(e) => {
              setServiceId(e.target.value);
              setCursor(undefined);
            }}
            className="rounded border border-border bg-canvas px-2.5 py-1.5 text-xs"
          >
            <option value="">All Services</option>
            {(servicesQuery.data?.content ?? []).map((s) => (
              <option key={s.id} value={s.id}>
                {s.name} ({s.environment})
              </option>
            ))}
          </select>

          <select
            aria-label="Filter logs by level"
            value={level}
            onChange={(e) => {
              setLevel(e.target.value);
              setCursor(undefined);
            }}
            className="rounded border border-border bg-canvas px-2.5 py-1.5 text-xs"
          >
            <option value="">All Levels</option>
            <option value="FATAL">FATAL</option>
            <option value="ERROR">ERROR</option>
            <option value="WARN">WARN</option>
            <option value="INFO">INFO</option>
            <option value="DEBUG">DEBUG</option>
          </select>

          <select
            aria-label="Filter logs by environment"
            value={environment}
            onChange={(e) => {
              setEnvironment(e.target.value);
              setCursor(undefined);
            }}
            className="rounded border border-border bg-canvas px-2.5 py-1.5 text-xs"
          >
            <option value="">All Environments</option>
            <option value="PRODUCTION">PRODUCTION</option>
            <option value="STAGING">STAGING</option>
            <option value="DEVELOPMENT">DEVELOPMENT</option>
          </select>

          <div className="relative">
            <Search className="h-3.5 w-3.5 text-muted absolute left-2.5 top-2.5" aria-hidden="true" />
            <input
              aria-label="Search log message keyword"
              value={keyword}
              onChange={(e) => {
                setKeyword(e.target.value);
                setCursor(undefined);
              }}
              placeholder="Message keyword..."
              className="w-full rounded border border-border bg-canvas pl-8 pr-2.5 py-1.5 text-xs"
            />
          </div>

          <input
            aria-label="Filter by traceId"
            value={traceId}
            onChange={(e) => {
              setTraceId(e.target.value);
              setCursor(undefined);
            }}
            placeholder="traceId..."
            className="rounded border border-border bg-canvas px-2.5 py-1.5 text-xs font-mono"
          />
        </div>
      </Card>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
        <div className={selectedLogId ? 'lg:col-span-2' : 'lg:col-span-3'}>
          {logsQuery.isLoading ? (
            <LoadingPanel label="Querying sanitized logs..." />
          ) : logsQuery.isError ? (
            <ErrorPanel message={(logsQuery.error as Error).message} onRetry={() => void logsQuery.refetch()} />
          ) : (logsQuery.data?.items ?? []).length === 0 ? (
            <EmptyPanel title="No matching log events" description="Adjust filters or ingest sample logs via service credentials." />
          ) : (
            <Card className="p-0 overflow-hidden">
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="border-b border-border bg-elevated/60 text-muted uppercase">
                    <tr>
                      <th className="px-3 py-2.5">Timestamp</th>
                      <th className="px-3 py-2.5">Level</th>
                      <th className="px-3 py-2.5">Service</th>
                      <th className="px-3 py-2.5">Message</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-border">
                    {logsQuery.data!.items.map((l) => (
                      <tr
                        key={l.id}
                        onClick={() => setSelectedLogId(l.id)}
                        className="cursor-pointer hover:bg-elevated/40"
                      >
                        <td className="px-3 py-2 font-mono text-[11px] text-muted whitespace-nowrap">
                          {formatDateTime(l.occurredAt)}
                        </td>
                        <td className="px-3 py-2">
                          <LogLevelBadge level={l.level} />
                        </td>
                        <td className="px-3 py-2 whitespace-nowrap text-muted">{l.serviceName}</td>
                        <td className="px-3 py-2 font-mono text-[11px] max-w-xl truncate">{l.message}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              {logsQuery.data?.hasMore && logsQuery.data.nextCursor && (
                <div className="p-3 border-t border-border flex justify-end">
                  <button
                    type="button"
                    onClick={() => setCursor(logsQuery.data!.nextCursor)}
                    className="rounded border border-border px-3 py-1 text-xs hover:bg-elevated"
                  >
                    Load Older Logs
                  </button>
                </div>
              )}
            </Card>
          )}
        </div>

        {selectedLogId && (
          <Card className="h-fit space-y-3">
            <div className="flex items-center justify-between">
              <h2 className="text-sm font-semibold">Log Event Payload</h2>
              <button
                type="button"
                onClick={() => setSelectedLogId(null)}
                aria-label="Close log details"
                className="text-muted hover:text-fg"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            {logDetailQuery.isLoading ? (
              <LoadingPanel label="Loading detail..." />
            ) : logDetailQuery.data ? (
              <div className="space-y-2.5 text-xs">
                <div className="flex items-center gap-2">
                  <LogLevelBadge level={logDetailQuery.data.level} />
                  <span className="font-mono text-muted">{logDetailQuery.data.eventId}</span>
                </div>
                <p className="font-mono text-fg break-words bg-canvas p-2.5 rounded border border-border">
                  {logDetailQuery.data.message}
                </p>
                {logDetailQuery.data.exceptionType && (
                  <p className="font-mono text-red-400">Exception: {logDetailQuery.data.exceptionType}</p>
                )}
                {logDetailQuery.data.stackTrace && (
                  <pre className="overflow-x-auto rounded bg-canvas p-2.5 border border-border font-mono text-[11px] text-rose-300">
                    {logDetailQuery.data.stackTrace}
                  </pre>
                )}
                <div>
                  <p className="font-semibold text-muted mb-1">Attributes</p>
                  <pre className="overflow-x-auto rounded bg-canvas p-2.5 border border-border font-mono text-[11px]">
                    {JSON.stringify(logDetailQuery.data.attributes, null, 2)}
                  </pre>
                </div>
              </div>
            ) : null}
          </Card>
        )}
      </div>
    </div>
  );
}
