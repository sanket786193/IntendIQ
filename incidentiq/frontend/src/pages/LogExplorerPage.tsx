import { useEffect, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { useSearchParams } from 'react-router-dom';
import { Pause, Play, Search, X } from 'lucide-react';
import { logApi, serviceApi } from '@/lib/endpoints';
import { Card, LogLevelBadge, formatDateTime } from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, LoadingPanel, PageHeader } from '@/components/ui/DataState';
import { JsonViewer } from '@/shared/components/JsonViewer';
import { useDebouncedValue } from '@/shared/hooks/useDebouncedValue';
import { useResolvedProjectId } from '@/shared/hooks/useProjectPath';

export function LogExplorerPage({ lockedServiceId }: { lockedServiceId?: string } = {}) {
  const projectId = useResolvedProjectId();
  const [params, setParams] = useSearchParams();

  const [serviceId, setServiceId] = useState(lockedServiceId || params.get('serviceId') || '');
  const [correlation, setCorrelation] = useState(params.get('correlationId') || '');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [live, setLive] = useState(false);
  const [level, setLevel] = useState(params.get('level') || '');
  const [environment, setEnvironment] = useState(params.get('environment') || '');
  const [keyword, setKeyword] = useState(params.get('keyword') || params.get('messageKeyword') || '');
  const [traceId, setTraceId] = useState(params.get('traceId') || '');
  const [cursor, setCursor] = useState<string | undefined>(undefined);
  const [cursorStack, setCursorStack] = useState<Array<string | undefined>>([]);
  const [selectedLogId, setSelectedLogId] = useState<string | null>(null);

  useEffect(() => {
    setCursor(undefined);
    setCursorStack([]);
    setSelectedLogId(null);
    if (lockedServiceId) setServiceId(lockedServiceId);
  }, [projectId, lockedServiceId]);

  const servicesQuery = useQuery({
    queryKey: ['services', projectId],
    queryFn: () => serviceApi.list(projectId!),
    enabled: Boolean(projectId),
  });

  const serviceNameMap = new Map((servicesQuery.data?.content ?? []).map((s) => [s.id, s.name]));

  const message = useDebouncedValue(keyword, 300);
  const trace = useDebouncedValue(traceId, 300);
  const correlationId = useDebouncedValue(correlation, 300);

  useEffect(() => {
    if (lockedServiceId) return;
    const next = new URLSearchParams();
    if (serviceId) next.set('serviceId', serviceId);
    if (environment) next.set('environment', environment);
    if (level) next.set('level', level);
    if (traceId) next.set('traceId', traceId);
    if (correlation) next.set('correlationId', correlation);
    if (keyword) next.set('keyword', keyword);
    if (next.toString() !== params.toString()) {
      setParams(next, { replace: true });
    }
  }, [params, setParams, serviceId, environment, level, traceId, correlation, keyword, lockedServiceId]);

  const toIsoOrUndefined = (raw: string): string | undefined => {
    if (!raw) return undefined;
    const d = new Date(raw);
    return Number.isNaN(d.getTime()) ? undefined : d.toISOString();
  };

  const resetPaging = () => {
    setCursor(undefined);
    setCursorStack([]);
  };

  const logsQuery = useQuery({
    queryKey: [
      'logs',
      projectId,
      lockedServiceId || serviceId,
      level,
      environment,
      message,
      trace,
      correlationId,
      from,
      to,
      cursor,
    ],
    refetchInterval: live && !cursor ? 5000 : false,
    queryFn: ({ signal }) => {
      const filterPayload = {
        serviceId: lockedServiceId || serviceId || undefined,
        level: level || undefined,
        environment: environment || undefined,
        messageKeyword: message || undefined,
        traceId: trace || undefined,
        correlationId: correlationId || undefined,
        startTime: toIsoOrUndefined(from),
        endTime: toIsoOrUndefined(to),
        cursor,
        limit: '50',
      };
      return lockedServiceId
        ? logApi.searchService(projectId!, lockedServiceId, filterPayload, signal)
        : logApi.search(projectId!, filterPayload, signal);
    },
    enabled: Boolean(projectId),
  });

  const logDetailQuery = useQuery({
    queryKey: ['logs', projectId, 'detail', selectedLogId],
    queryFn: () => logApi.detail(projectId!, selectedLogId!),
    enabled: Boolean(projectId && selectedLogId),
  });

  if (!projectId) {
    return <EmptyPanel title="No project selected" description="Select a project to explore logs." />;
  }

  return (
    <div className="space-y-4">
      {!lockedServiceId && (
        <PageHeader
          title="Production Log Explorer"
          subtitle="Keyset cursor search over sanitized structured logs, distributed trace IDs & exception stacks"
          actions={
            <button
              type="button"
              className={live ? 'primary' : 'secondary'}
              aria-pressed={live}
              onClick={() => {
                resetPaging();
                setLive((v) => !v);
              }}
            >
              {live ? <Pause className="h-3.5 w-3.5" aria-hidden="true" /> : <Play className="h-3.5 w-3.5" aria-hidden="true" />}
              <span>{live ? 'Pause updates' : 'Live every 5s'}</span>
            </button>
          }
        />
      )}

      <Card className="p-3 space-y-3">
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-6 gap-2.5">
          {!lockedServiceId && (
            <select
              aria-label="Filter logs by service"
              value={serviceId}
              onChange={(e) => {
                setServiceId(e.target.value);
                resetPaging();
              }}
              className="field text-xs"
            >
              <option value="">All Services</option>
              {(servicesQuery.data?.content ?? []).map((s) => (
                <option key={s.id} value={s.id}>
                  {s.name} ({s.environment})
                </option>
              ))}
            </select>
          )}

          <select
            aria-label="Filter logs by level"
            value={level}
            onChange={(e) => {
              setLevel(e.target.value);
              resetPaging();
            }}
            className="field text-xs"
          >
            <option value="">All Levels</option>
            <option value="FATAL">FATAL</option>
            <option value="ERROR">ERROR</option>
            <option value="WARN">WARN</option>
            <option value="INFO">INFO</option>
            <option value="DEBUG">DEBUG</option>
            <option value="TRACE">TRACE</option>
          </select>

          <select
            aria-label="Filter logs by environment"
            value={environment}
            onChange={(e) => {
              setEnvironment(e.target.value);
              resetPaging();
            }}
            className="field text-xs"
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
                resetPaging();
              }}
              placeholder="Message keyword..."
              className="field pl-8 text-xs"
            />
          </div>

          <input
            aria-label="Filter by traceId"
            value={traceId}
            onChange={(e) => {
              setTraceId(e.target.value);
              resetPaging();
            }}
            placeholder="traceId..."
            className="field text-xs font-mono"
          />

          <input
            aria-label="Correlation ID"
            value={correlation}
            onChange={(e) => {
              setCorrelation(e.target.value);
              resetPaging();
            }}
            placeholder="correlationId..."
            className="field text-xs font-mono"
          />
        </div>

        <div className="flex flex-wrap items-center justify-between gap-3 pt-2 border-t border-border/60 text-xs">
          <div className="flex flex-wrap items-center gap-3">
            <label className="flex items-center gap-1.5 text-muted">
              <span>From</span>
              <input
                type="datetime-local"
                className="field w-auto text-xs py-1"
                value={from}
                onChange={(e) => {
                  setFrom(e.target.value);
                  resetPaging();
                }}
              />
            </label>
            <label className="flex items-center gap-1.5 text-muted">
              <span>To</span>
              <input
                type="datetime-local"
                className="field w-auto text-xs py-1"
                value={to}
                onChange={(e) => {
                  setTo(e.target.value);
                  resetPaging();
                }}
              />
            </label>
          </div>

          {lockedServiceId && (
            <button
              type="button"
              className={live ? 'primary' : 'secondary'}
              aria-pressed={live}
              onClick={() => {
                resetPaging();
                setLive((v) => !v);
              }}
            >
              {live ? 'Pause updates' : 'Live every 5s'}
            </button>
          )}
        </div>
      </Card>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
        <div className={selectedLogId ? 'lg:col-span-2' : 'lg:col-span-3'}>
          {logsQuery.isLoading ? (
            <LoadingPanel label="Querying sanitized logs..." />
          ) : logsQuery.isError ? (
            <ErrorPanel
              message={(logsQuery.error as Error).message}
              onRetry={() => void logsQuery.refetch()}
            />
          ) : (logsQuery.data?.items ?? []).length === 0 ? (
            <EmptyPanel title="No logs found" description="Try broadening level or time filters." />
          ) : (
            <Card className="p-0 overflow-hidden">
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="border-b border-border bg-elevated/70 text-[11px] font-semibold uppercase tracking-wider text-muted">
                    <tr>
                      <th className="px-3 py-2.5">Occurred</th>
                      <th className="px-3 py-2.5">Level</th>
                      <th className="px-3 py-2.5">Service</th>
                      <th className="px-3 py-2.5">Message</th>
                      <th className="px-3 py-2.5">Trace ID</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-border/80 font-mono">
                    {logsQuery.data!.items.map((log) => (
                      <tr
                        key={log.id}
                        onClick={() => setSelectedLogId(log.id)}
                        className={`cursor-pointer hover:bg-elevated/60 ${
                          selectedLogId === log.id ? 'bg-accent' : ''
                        }`}
                      >
                        <td className="px-3 py-2 text-[11px] text-muted whitespace-nowrap tabular-nums">
                          {formatDateTime(log.occurredAt)}
                        </td>
                        <td className="px-3 py-2">
                          <LogLevelBadge level={log.level} />
                        </td>
                        <td className="px-3 py-2 text-xs text-fg whitespace-nowrap font-sans font-medium">
                          {log.serviceName || serviceNameMap.get(log.serviceId) || log.serviceId}
                        </td>
                        <td className="px-3 py-2 text-xs text-fg max-w-lg truncate font-sans">
                          {log.message}
                        </td>
                        <td className="px-3 py-2 text-[11px] text-muted whitespace-nowrap">
                          {log.traceId ?? '—'}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              <div className="flex items-center justify-between border-t border-border px-4 py-2.5 text-xs">
                <span className="text-muted tabular-nums">
                  Showing {logsQuery.data!.items.length} records
                  {cursorStack.length > 0 && ` • Page ${cursorStack.length + 1}`}
                </span>
                <div className="flex items-center gap-2">
                  {cursorStack.length > 0 && (
                    <button
                      type="button"
                      onClick={() => {
                        const prev = [...cursorStack];
                        const prior = prev.pop();
                        setCursorStack(prev);
                        setCursor(prior);
                      }}
                      className="secondary"
                    >
                      Newer
                    </button>
                  )}
                  {logsQuery.data!.hasMore && logsQuery.data!.nextCursor && (
                    <button
                      type="button"
                      onClick={() => {
                        setCursorStack((s) => [...s, cursor]);
                        setCursor(logsQuery.data!.nextCursor);
                      }}
                      className="secondary"
                    >
                      Load older
                    </button>
                  )}
                </div>
              </div>
            </Card>
          )}
        </div>

        {selectedLogId && (
          <Card className="h-fit space-y-3">
            <div className="flex items-center justify-between border-b border-border pb-2">
              <h2 className="text-sm font-semibold">Log Event Details</h2>
              <button
                type="button"
                onClick={() => setSelectedLogId(null)}
                aria-label="Close log details"
                className="rounded p-1 text-muted hover:text-fg"
              >
                <X className="h-4 w-4" aria-hidden="true" />
              </button>
            </div>
            {logDetailQuery.isLoading ? (
              <LoadingPanel label="Fetching structured payload..." />
            ) : logDetailQuery.error ? (
              <ErrorPanel message={(logDetailQuery.error as Error).message} />
            ) : logDetailQuery.data ? (
              <div className="space-y-3 text-xs">
                <div className="flex items-center justify-between gap-2">
                  <LogLevelBadge level={logDetailQuery.data.level} />
                  <span className="font-mono text-[11px] text-muted">{logDetailQuery.data.environment}</span>
                </div>

                <div>
                  <p className="text-muted font-semibold mb-1">Sanitized Message</p>
                  <p className="rounded border border-border bg-canvas p-2.5 text-fg whitespace-pre-wrap">
                    {logDetailQuery.data.message}
                  </p>
                </div>

                <dl className="grid grid-cols-1 gap-1.5 rounded border border-border bg-canvas p-2.5 font-mono text-[11px]">
                  <div className="flex justify-between gap-2">
                    <dt className="text-muted">Event ID</dt>
                    <dd className="break-all">{logDetailQuery.data.eventId}</dd>
                  </div>
                  {logDetailQuery.data.traceId && (
                    <div className="flex justify-between gap-2">
                      <dt className="text-muted">Trace ID</dt>
                      <dd className="break-all">
                        <button
                          type="button"
                          onClick={() => {
                            setTraceId(logDetailQuery.data!.traceId!);
                            resetPaging();
                          }}
                          className="text-fg underline underline-offset-2 hover:opacity-80 text-right"
                        >
                          {logDetailQuery.data.traceId}
                        </button>
                      </dd>
                    </div>
                  )}
                  {logDetailQuery.data.correlationId && (
                    <div className="flex justify-between gap-2">
                      <dt className="text-muted">Correlation ID</dt>
                      <dd className="break-all">{logDetailQuery.data.correlationId}</dd>
                    </div>
                  )}
                  {logDetailQuery.data.loggerName && (
                    <div className="flex justify-between gap-2">
                      <dt className="text-muted">Logger</dt>
                      <dd className="break-all">{logDetailQuery.data.loggerName}</dd>
                    </div>
                  )}
                  {logDetailQuery.data.exceptionType && (
                    <div className="flex justify-between gap-2">
                      <dt className="text-muted">Exception</dt>
                      <dd className="text-red-400 break-all">{logDetailQuery.data.exceptionType}</dd>
                    </div>
                  )}
                </dl>

                {logDetailQuery.data.stackTrace && (
                  <div>
                    <p className="text-muted font-semibold mb-1">Stack Trace</p>
                    <pre className="max-h-56 overflow-auto rounded border border-border bg-canvas p-2.5 font-mono text-[11px] text-red-300">
                      {logDetailQuery.data.stackTrace}
                    </pre>
                  </div>
                )}

                {Object.keys(logDetailQuery.data.attributes || {}).length > 0 && (
                  <JsonViewer data={logDetailQuery.data.attributes} title="Structured Attributes" />
                )}
              </div>
            ) : null}
          </Card>
        )}
      </div>
    </div>
  );
}
