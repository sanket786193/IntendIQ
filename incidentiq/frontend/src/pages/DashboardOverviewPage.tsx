import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { AlertCircle, BookOpen, BrainCircuit, CheckCircle2, Flame, Radio, Server } from 'lucide-react';
import { useProject } from '@/context/ProjectContext';
import { dashboardApi, incidentApi } from '@/lib/endpoints';
import { Card, SeverityBadge, StatusBadge, formatDurationSeconds } from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, LoadingPanel } from '@/components/ui/DataState';
import { useProjectSse } from '@/hooks/useProjectSse';

const RANGES = ['1H', '24H', '7D', '30D'] as const;

export function DashboardOverviewPage() {
  const { activeProjectId } = useProject();
  const [range, setRange] = useState<(typeof RANGES)[number]>('24H');
  const { sseStatus, recentEvents } = useProjectSse(activeProjectId);

  const overviewQuery = useQuery({
    queryKey: ['dashboard', activeProjectId, 'overview', range],
    queryFn: () => dashboardApi.overview(activeProjectId!, range),
    enabled: Boolean(activeProjectId),
  });

  const trendsQuery = useQuery({
    queryKey: ['dashboard', activeProjectId, 'trends', range],
    queryFn: () => dashboardApi.incidentTrends(activeProjectId!, range),
    enabled: Boolean(activeProjectId),
  });

  const logVolumeQuery = useQuery({
    queryKey: ['dashboard', activeProjectId, 'log-volume', range],
    queryFn: () => dashboardApi.logVolume(activeProjectId!, range),
    enabled: Boolean(activeProjectId),
  });

  const serviceSummaryQuery = useQuery({
    queryKey: ['dashboard', activeProjectId, 'service-summary', range],
    queryFn: () => dashboardApi.serviceSummary(activeProjectId!, range),
    enabled: Boolean(activeProjectId),
  });

  const activeIncidentsQuery = useQuery({
    queryKey: ['incidents', activeProjectId, 'top-active'],
    queryFn: () => incidentApi.list(activeProjectId!, { size: '5' }),
    enabled: Boolean(activeProjectId),
  });

  if (!activeProjectId) {
    return (
      <EmptyPanel
        title="No Project Selected"
        description="Create or select an IncidentIQ project to inspect operational dashboards."
        action={
          <Link to="/onboarding" className="rounded-md bg-blue-600 px-3 py-1.5 text-xs font-semibold text-white">
            Create First Project
          </Link>
        }
      />
    );
  }

  if (overviewQuery.isLoading) return <LoadingPanel label="Loading operational overview..." />;
  if (overviewQuery.isError) {
    return (
      <ErrorPanel
        message={(overviewQuery.error as Error).message || 'Failed to load overview metrics'}
        onRetry={() => void overviewQuery.refetch()}
      />
    );
  }

  const ov = overviewQuery.data!;
  const trendData = (trendsQuery.data?.series ?? []).map((p) => ({
    ...p,
    label: new Date(p.bucketStart).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
  }));
  const logData = (logVolumeQuery.data?.series ?? []).map((p) => ({
    ...p,
    label: new Date(p.bucketStart).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
  }));

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold tracking-tight">Operational Command Overview</h1>
          <p className="text-xs text-muted">
            Real-time production incidents, error rates, AI triage & knowledge health
          </p>
        </div>

        <div className="flex items-center gap-1.5 rounded-lg border border-border bg-surface p-1">
          {RANGES.map((r) => (
            <button
              key={r}
              type="button"
              onClick={() => setRange(r)}
              className={`rounded px-2.5 py-1 text-xs font-semibold transition-colors ${
                range === r ? 'bg-blue-600 text-white' : 'text-muted hover:text-fg'
              }`}
            >
              {r}
            </button>
          ))}
        </div>
      </div>

      {/* KPI Strip */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6 gap-3">
        <Card>
          <div className="flex items-center justify-between text-xs text-muted mb-1">
            <span>Active Incidents</span>
            <Flame className="h-4 w-4 text-red-400" aria-hidden="true" />
          </div>
          <p className="text-2xl font-bold tabular-nums">{ov.activeIncidents}</p>
          <p className="text-[11px] text-red-400 mt-1 tabular-nums">
            {ov.criticalIncidents} Critical &bull; {ov.highIncidents} High
          </p>
        </Card>

        <Card>
          <div className="flex items-center justify-between text-xs text-muted mb-1">
            <span>Resolved ({range})</span>
            <CheckCircle2 className="h-4 w-4 text-emerald-400" aria-hidden="true" />
          </div>
          <p className="text-2xl font-bold tabular-nums">{ov.resolvedInPeriod}</p>
          <p className="text-[11px] text-muted mt-1 tabular-nums">
            MTTR: {formatDurationSeconds(ov.meanTimeToResolveSeconds)}
          </p>
        </Card>

        <Card>
          <div className="flex items-center justify-between text-xs text-muted mb-1">
            <span>Error Rate</span>
            <AlertCircle className="h-4 w-4 text-amber-400" aria-hidden="true" />
          </div>
          <p className="text-2xl font-bold tabular-nums">{ov.errorRatePercent}%</p>
          <p className="text-[11px] text-muted mt-1 tabular-nums">
            {ov.errorLogsInPeriod.toLocaleString()} / {ov.totalLogsInPeriod.toLocaleString()} logs
          </p>
        </Card>

        <Card>
          <div className="flex items-center justify-between text-xs text-muted mb-1">
            <span>Active Services</span>
            <Server className="h-4 w-4 text-sky-400" aria-hidden="true" />
          </div>
          <p className="text-2xl font-bold tabular-nums">{ov.activeServices}</p>
          <p className="text-[11px] text-muted mt-1 tabular-nums">
            MTTA: {formatDurationSeconds(ov.meanTimeToAcknowledgeSeconds)}
          </p>
        </Card>

        <Card>
          <div className="flex items-center justify-between text-xs text-muted mb-1">
            <span>AI RCAs Completed</span>
            <BrainCircuit className="h-4 w-4 text-violet-400" aria-hidden="true" />
          </div>
          <p className="text-2xl font-bold tabular-nums">{ov.aiAnalysesCompleted}</p>
          <p className="text-[11px] text-muted mt-1">Grounded hypotheses</p>
        </Card>

        <Card>
          <div className="flex items-center justify-between text-xs text-muted mb-1">
            <span>Indexed Runbooks</span>
            <BookOpen className="h-4 w-4 text-cyan-400" aria-hidden="true" />
          </div>
          <p className="text-2xl font-bold tabular-nums">{ov.knowledgeDocumentsIndexed}</p>
          <p className="text-[11px] text-muted mt-1">Hybrid pgvector ready</p>
        </Card>
      </div>

      {/* Charts Grid */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <Card>
          <h2 className="text-sm font-semibold mb-3">Incident Creation & Resolution Trend</h2>
          <div className="h-64">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={trendData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#243044" />
                <XAxis dataKey="label" tick={{ fontSize: 11, fill: '#9CA3AF' }} />
                <YAxis allowDecimals={false} tick={{ fontSize: 11, fill: '#9CA3AF' }} />
                <Tooltip contentStyle={{ backgroundColor: '#111827', borderColor: '#243044', fontSize: 12 }} />
                <Bar dataKey="criticalCount" stackId="a" name="Critical" fill="#EF4444" />
                <Bar dataKey="highCount" stackId="a" name="High" fill="#F97316" />
                <Bar dataKey="resolvedCount" name="Resolved" fill="#10B981" />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </Card>

        <Card>
          <h2 className="text-sm font-semibold mb-3">Log Ingestion & Error Volume</h2>
          <div className="h-64">
            <ResponsiveContainer width="100%" height="100%">
              <AreaChart data={logData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#243044" />
                <XAxis dataKey="label" tick={{ fontSize: 11, fill: '#9CA3AF' }} />
                <YAxis allowDecimals={false} tick={{ fontSize: 11, fill: '#9CA3AF' }} />
                <Tooltip contentStyle={{ backgroundColor: '#111827', borderColor: '#243044', fontSize: 12 }} />
                <Area type="monotone" dataKey="totalLogs" name="Total Logs" stroke="#3B82F6" fill="#3B82F6" fillOpacity={0.18} />
                <Area type="monotone" dataKey="errorLogs" name="Error Logs" stroke="#EF4444" fill="#EF4444" fillOpacity={0.35} />
              </AreaChart>
            </ResponsiveContainer>
          </div>
        </Card>
      </div>

      {/* Bottom Panels */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
        <Card className="lg:col-span-2">
          <div className="flex items-center justify-between mb-3">
            <h2 className="text-sm font-semibold">Service Health Breakdown</h2>
            <Link to="/services" className="text-xs text-blue-400 hover:underline">
              Manage services
            </Link>
          </div>
          {(serviceSummaryQuery.data ?? []).length === 0 ? (
            <EmptyPanel title="No active services" description="Register services to view telemetry breakdowns." />
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="border-b border-border text-muted uppercase">
                  <tr>
                    <th className="py-2 pr-3">Service</th>
                    <th className="py-2 pr-3">Env</th>
                    <th className="py-2 pr-3">Active Incidents</th>
                    <th className="py-2 pr-3">Logs ({range})</th>
                    <th className="py-2">Error Rate</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-border">
                  {(serviceSummaryQuery.data ?? []).map((svc) => (
                    <tr key={svc.serviceId}>
                      <td className="py-2.5 pr-3 font-medium">{svc.serviceName}</td>
                      <td className="py-2.5 pr-3 font-mono text-[11px]">{svc.environment}</td>
                      <td className="py-2.5 pr-3 tabular-nums">{svc.activeIncidents}</td>
                      <td className="py-2.5 pr-3 tabular-nums">{svc.totalLogsInPeriod.toLocaleString()}</td>
                      <td className="py-2.5 tabular-nums">
                        <span className={svc.errorRatePercent >= 5 ? 'text-red-400 font-semibold' : 'text-emerald-400'}>
                          {svc.errorRatePercent}%
                        </span>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </Card>

        <Card>
          <div className="flex items-center justify-between mb-3">
            <h2 className="text-sm font-semibold flex items-center gap-2">
              <Radio className="h-4 w-4 text-emerald-400" aria-hidden="true" />
              Live Event Stream ({sseStatus})
            </h2>
          </div>
          <div className="space-y-2 max-h-60 overflow-y-auto">
            {recentEvents.length === 0 ? (
              <p className="text-xs text-muted py-4 text-center">
                Listening on project SSE stream for live incident, AI analysis & indexing updates...
              </p>
            ) : (
              recentEvents.map((ev) => (
                <div key={ev.id} className="rounded border border-border bg-canvas p-2 text-xs">
                  <div className="flex items-center justify-between gap-2 mb-1">
                    <span className="font-mono text-[11px] text-blue-400">{ev.eventType}</span>
                    <SeverityBadge severity={ev.severity} />
                  </div>
                  <p className="text-fg truncate">{ev.title}</p>
                </div>
              ))
            )}
          </div>

          {(activeIncidentsQuery.data?.content ?? []).length > 0 && (
            <div className="mt-4 pt-3 border-t border-border">
              <p className="text-xs font-semibold text-muted mb-2">Recent Incidents</p>
              <div className="space-y-1.5">
                {activeIncidentsQuery.data!.content.slice(0, 3).map((inc) => (
                  <Link
                    key={inc.id}
                    to={`/incidents/${inc.id}`}
                    className="flex items-center justify-between rounded px-2 py-1.5 hover:bg-elevated text-xs"
                  >
                    <span className="truncate font-medium">
                      <span className="font-mono text-blue-400 mr-1.5">{inc.reference}</span>
                      {inc.title}
                    </span>
                    <StatusBadge status={inc.status} />
                  </Link>
                ))}
              </div>
            </div>
          )}
        </Card>
      </div>
    </div>
  );
}
