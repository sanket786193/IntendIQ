import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link, useOutletContext } from 'react-router-dom';
import {
  Activity,
  AlertCircle,
  BookOpen,
  BrainCircuit,
  CheckCircle2,
  Flame,
  Plus,
  Radio,
  Server,
} from 'lucide-react';
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  Legend,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { useProject } from '@/context/ProjectContext';
import { useTheme } from '@/context/ThemeContext';
import { dashboardApi, incidentApi } from '@/lib/endpoints';
import {
  Card,
  MetricCard,
  SeverityBadge,
  StatusBadge,
  formatDurationSeconds,
} from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, LoadingPanel, PageHeader } from '@/components/ui/DataState';
import { ChartContainer } from '@/shared/components/ChartContainer';
import { buildProjectPath, useResolvedProjectId } from '@/shared/hooks/useProjectPath';
import { getMonochromeChartTheme } from '@/shared/utils/chartTheme';
import type { LiveEventEntry } from '@/hooks/useProjectSse';

export function DashboardOverviewPage() {
  const { activeProject } = useProject();
  const { resolvedScheme } = useTheme();
  const chart = getMonochromeChartTheme(resolvedScheme);
  const projectId = useResolvedProjectId();
  const outlet = useOutletContext<{
    sseStatus: string;
    recentEvents: LiveEventEntry[];
  }>() ?? { sseStatus: 'disconnected', recentEvents: [] };

  const [range, setRange] = useState<'24H' | '7D' | '30D'>('24H');
  const [environment, setEnvironment] = useState('');
  const [serviceId, setServiceId] = useState('');

  const canManageOverview = ['OWNER', 'MAINTAINER'].includes(activeProject?.currentUserRole || '');

  const overviewQuery = useQuery({
    queryKey: ['dashboard', projectId, 'overview', range],
    queryFn: () => dashboardApi.overview(projectId!, range),
    enabled: Boolean(projectId) && canManageOverview,
  });

  const responseMetricsQuery = useQuery({
    queryKey: ['dashboard', projectId, 'response-metrics', range],
    queryFn: () => dashboardApi.responseMetrics(projectId!, range),
    enabled: Boolean(projectId) && !canManageOverview,
  });

  const seriesParams = new URLSearchParams();
  if (serviceId) seriesParams.set('serviceId', serviceId);
  if (environment) seriesParams.set('environment', environment);

  const trendsQuery = useQuery({
    queryKey: ['dashboard', projectId, 'incident-trends', range, serviceId, environment],
    queryFn: () => dashboardApi.incidentTrends(projectId!, range, seriesParams),
    enabled: Boolean(projectId),
  });

  const logVolumeQuery = useQuery({
    queryKey: ['dashboard', projectId, 'log-volume', range, serviceId, environment],
    queryFn: () => dashboardApi.logVolume(projectId!, range, seriesParams),
    enabled: Boolean(projectId),
  });

  const serviceSummaryQuery = useQuery({
    queryKey: ['dashboard', projectId, 'service-summary', range],
    queryFn: () => dashboardApi.serviceSummary(projectId!, range),
    enabled: Boolean(projectId),
  });

  const activeIncidentsQuery = useQuery({
    queryKey: ['incidents', projectId, 'recent-active'],
    queryFn: () => incidentApi.list(projectId!, { limit: '5' }),
    enabled: Boolean(projectId),
  });

  if (!projectId) {
    return (
      <EmptyPanel
        title="No Active Project Selected"
        description="Create or select a project to monitor production logs, detection rules, and AI incidents."
        action={
          <Link to="/onboarding" className="primary">
            <Plus className="h-3.5 w-3.5" aria-hidden="true" />
            Launch Guided Setup
          </Link>
        }
      />
    );
  }

  if (canManageOverview && overviewQuery.isLoading) {
    return <LoadingPanel label="Loading operational overview..." />;
  }

  if (canManageOverview && overviewQuery.isError) {
    return (
      <ErrorPanel
        message={(overviewQuery.error as Error).message}
        onRetry={() => void overviewQuery.refetch()}
      />
    );
  }

  const ov = overviewQuery.data;

  const trendData = (trendsQuery.data?.series ?? []).map((b) => ({
    ...b,
    label: new Date(b.bucketStart).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
  }));

  const logData = (logVolumeQuery.data?.series ?? []).map((b) => ({
    ...b,
    label: new Date(b.bucketStart).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' }),
  }));

  return (
    <div className="space-y-5">
      <PageHeader
        meta={<span>Project: <strong className="text-fg">{activeProject?.name ?? 'Workspace'}</strong></span>}
        title="Operational Command Overview"
        subtitle={`Real-time log telemetry, incident velocity & AI investigation metrics (${range})`}
        actions={
          <div className="flex flex-wrap items-center gap-2">
            <div className="flex items-center gap-1 rounded-md border border-border bg-surface p-1">
              {(['24H', '7D', '30D'] as const).map((r) => (
                <button
                  key={r}
                  type="button"
                  onClick={() => setRange(r)}
                  className={`rounded px-2.5 py-1 text-xs font-semibold transition-colors duration-150 ${
                    range === r ? 'bg-primary text-primary-fg' : 'text-muted hover:text-fg'
                  }`}
                >
                  {r}
                </button>
              ))}
            </div>
            <Link to={buildProjectPath(projectId, 'incidents')} className="secondary">
              All Incidents
            </Link>
          </div>
        }
      />

      {ov ? (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6 gap-3">
          <MetricCard
            label="Active Incidents"
            value={ov.activeIncidents}
            tone={ov.activeIncidents > 0 ? 'critical' : 'default'}
            icon={<Flame className="h-4 w-4 text-red-400" aria-hidden="true" />}
            hint={`${ov.criticalIncidents} Critical • ${ov.highIncidents} High`}
          />
          <MetricCard
            label={`Resolved (${range})`}
            value={ov.resolvedInPeriod}
            tone="success"
            icon={<CheckCircle2 className="h-4 w-4 text-emerald-400" aria-hidden="true" />}
            hint={`MTTR: ${formatDurationSeconds(ov.meanTimeToResolveSeconds)}`}
          />
          <MetricCard
            label="Error Log Rate"
            value={`${ov.errorRatePercent}%`}
            tone={ov.errorRatePercent >= 5 ? 'critical' : 'default'}
            icon={<AlertCircle className="h-4 w-4 text-amber-400" aria-hidden="true" />}
            hint={`${ov.errorLogsInPeriod.toLocaleString()} / ${ov.totalLogsInPeriod.toLocaleString()} logs`}
          />
          <MetricCard
            label="Registered Services"
            value={ov.activeServices}
            icon={<Server className="h-4 w-4 text-muted" aria-hidden="true" />}
            hint={`MTTA: ${formatDurationSeconds(ov.meanTimeToAcknowledgeSeconds)}`}
          />
          <MetricCard
            label="AI RCAs Completed"
            value={ov.aiAnalysesCompleted}
            tone="accent"
            icon={<BrainCircuit className="h-4 w-4 text-muted" aria-hidden="true" />}
            hint="Verified structured analyses"
          />
          <MetricCard
            label="Indexed Knowledge"
            value={ov.knowledgeDocumentsIndexed}
            icon={<BookOpen className="h-4 w-4 text-muted" aria-hidden="true" />}
            hint={`${ov.recentUnreadNotifications} unread alerts`}
          />
        </div>
      ) : (
        <Card>
          {responseMetricsQuery.isPending ? (
            <p className="text-xs text-muted">Loading response metrics...</p>
          ) : responseMetricsQuery.error ? (
            <p role="alert" className="text-xs text-red-400">
              {(responseMetricsQuery.error as Error).message}
            </p>
          ) : (
            <div className="flex flex-wrap items-center justify-between gap-3 text-xs">
              <div className="flex flex-wrap items-center gap-4 tabular-nums">
                <span>
                  <Activity className="inline h-3.5 w-3.5 text-fg mr-1" aria-hidden="true" />
                  <strong>{responseMetricsQuery.data.activeIncidents}</strong> active
                </span>
                <span>
                  <strong>{responseMetricsQuery.data.resolvedIncidents}</strong> resolved
                </span>
                <span>MTTA: {formatDurationSeconds(responseMetricsQuery.data.mttaSeconds)}</span>
                <span>MTTR: {formatDurationSeconds(responseMetricsQuery.data.mttrSeconds)}</span>
              </div>
              <span className="text-muted">Aggregate AI cost usage restricted to Maintainer/Owner roles</span>
            </div>
          )}
        </Card>
      )}

      {/* Time-Series Filters */}
      <div className="toolbar">
        <span className="text-xs font-semibold text-muted">Time-Series Scope:</span>
        <select
          className="field w-auto text-xs"
          aria-label="Chart environment"
          value={environment}
          onChange={(e) => {
            setEnvironment(e.target.value);
            setServiceId('');
          }}
        >
          <option value="">All environments</option>
          {['PRODUCTION', 'STAGING', 'DEVELOPMENT'].map((k) => (
            <option key={k} value={k}>
              {k}
            </option>
          ))}
        </select>
        <select
          className="field w-auto text-xs"
          aria-label="Chart service"
          value={serviceId}
          onChange={(e) => setServiceId(e.target.value)}
        >
          <option value="">All services</option>
          {serviceSummaryQuery.data
            ?.filter((s) => !environment || s.environment === environment)
            .map((s) => (
              <option key={s.serviceId} value={s.serviceId}>
                {s.serviceName} ({s.environment})
              </option>
            ))}
        </select>
      </div>

      {/* Charts */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <ChartContainer
          title="Incident Creation & Resolution Trend"
          subtitle={`Range: ${range}`}
          unit="incidents / bucket"
          isPending={trendsQuery.isPending}
          error={trendsQuery.error as Error | null}
          empty={trendData.length === 0}
          emptyMessage="No incidents observed in this time range."
          tableColumns={['Bucket', 'Created', 'Critical', 'High', 'Resolved']}
          tableRows={trendData.map((r) => [
            r.label,
            r.totalCreated,
            r.criticalCount,
            r.highCount,
            r.resolvedCount,
          ])}
        >
          <ResponsiveContainer width="100%" height="100%">
            <BarChart data={trendData}>
              <Legend />
              <CartesianGrid strokeDasharray="3 3" stroke={chart.grid} vertical={false} />
              <XAxis dataKey="label" tick={{ fontSize: 11, fill: chart.axis }} stroke={chart.grid} />
              <YAxis allowDecimals={false} tick={{ fontSize: 11, fill: chart.axis }} stroke={chart.grid} />
              <Tooltip
                cursor={{ fill: 'transparent' }}
                contentStyle={chart.tooltipStyle}
              />
              <Bar dataKey="totalCreated" name="Created" fill={chart.seriesPrimary} radius={[3, 3, 0, 0]} />
              <Bar dataKey="resolvedCount" name="Resolved" fill={chart.seriesSecondary} radius={[3, 3, 0, 0]} />
            </BarChart>
          </ResponsiveContainer>
        </ChartContainer>

        <ChartContainer
          title="Log Ingestion & Error Volume"
          subtitle={`Range: ${range}`}
          unit="events / bucket"
          isPending={logVolumeQuery.isPending}
          error={logVolumeQuery.error as Error | null}
          empty={logData.length === 0}
          emptyMessage="No application logs ingested in this time range."
          tableColumns={['Bucket', 'Total Logs', 'Error Logs', 'Warn Logs', 'Fatal Logs']}
          tableRows={logData.map((r) => [r.label, r.totalLogs, r.errorLogs, r.warnLogs, r.fatalLogs])}
        >
          <ResponsiveContainer width="100%" height="100%">
            <AreaChart data={logData}>
              <Legend />
              <CartesianGrid strokeDasharray="3 3" stroke={chart.grid} vertical={false} />
              <XAxis dataKey="label" tick={{ fontSize: 11, fill: chart.axis }} stroke={chart.grid} />
              <YAxis allowDecimals={false} tick={{ fontSize: 11, fill: chart.axis }} stroke={chart.grid} />
              <Tooltip contentStyle={chart.tooltipStyle} />
              <Area
                type="monotone"
                dataKey="totalLogs"
                name="Total Logs"
                stroke={chart.seriesPrimary}
                fill={chart.seriesPrimary}
                strokeWidth={1.75}
                fillOpacity={0.12}
              />
              <Area
                type="monotone"
                dataKey="errorLogs"
                name="Error Logs"
                stroke={chart.seriesCritical}
                fill={chart.seriesCritical}
                strokeDasharray="4 3"
                strokeWidth={1.75}
                fillOpacity={0.18}
              />
            </AreaChart>
          </ResponsiveContainer>
        </ChartContainer>
      </div>

      {/* Bottom Panels */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
        <Card className="lg:col-span-2 space-y-3">
          <div className="flex items-center justify-between gap-2">
            <div>
              <h2 className="text-sm font-semibold">Observed Service Activity</h2>
              <p className="text-[11px] text-muted">
                Aggregated from stored ingestion telemetry; active registration does not imply runtime availability.
              </p>
            </div>
            <Link to={buildProjectPath(projectId, 'services')} className="text-xs text-fg underline-offset-2 hover:underline">
              Manage services
            </Link>
          </div>
          {serviceSummaryQuery.error ? (
            <p role="alert" className="text-xs text-red-400">
              {(serviceSummaryQuery.error as Error).message}
            </p>
          ) : serviceSummaryQuery.isPending ? (
            <p className="text-xs text-muted">Loading services...</p>
          ) : (serviceSummaryQuery.data ?? []).length === 0 ? (
            <EmptyPanel
              title="No active services"
              description="Register services to view per-service log volume and error rates."
            />
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead className="border-b border-border text-muted uppercase text-[11px]">
                  <tr>
                    <th className="py-2 pr-3">Service</th>
                    <th className="py-2 pr-3">Env</th>
                    <th className="py-2 pr-3">Status</th>
                    <th className="py-2 pr-3">Active Incidents</th>
                    <th className="py-2 pr-3">Logs ({range})</th>
                    <th className="py-2">Error Rate</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-border/70">
                  {(serviceSummaryQuery.data ?? []).map((svc) => (
                    <tr key={svc.serviceId} className="hover:bg-elevated/40">
                      <td className="py-2.5 pr-3 font-medium">
                        <Link
                          to={buildProjectPath(projectId, `services/${svc.serviceId}`)}
                          className="text-fg underline-offset-2 hover:underline"
                        >
                          {svc.serviceName}
                        </Link>
                      </td>
                      <td className="py-2.5 pr-3 font-mono text-[11px]">{svc.environment}</td>
                      <td className="py-2.5 pr-3">
                        <StatusBadge status={svc.status} />
                      </td>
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

        <Card className="space-y-4">
          <div>
            <div className="flex items-center justify-between mb-2">
              <h2 className="text-sm font-semibold flex items-center gap-2">
                <Radio className="h-4 w-4 text-emerald-400" aria-hidden="true" />
                Live Event Stream ({outlet.sseStatus})
              </h2>
            </div>
            <div className="space-y-2 max-h-52 overflow-y-auto">
              {outlet.recentEvents.length === 0 ? (
                <p className="text-xs text-muted py-4 text-center border border-dashed border-border rounded">
                  Listening on authenticated SSE stream for incidents, AI analyses & RAG updates.
                </p>
              ) : (
                outlet.recentEvents.map((ev) => (
                  <div key={ev.id} className="rounded border border-border bg-canvas p-2 text-xs">
                    <div className="flex items-center justify-between gap-2 mb-1">
                      <span className="font-mono text-[11px] text-fg font-semibold truncate">{ev.eventType}</span>
                      <SeverityBadge severity={ev.severity} />
                    </div>
                    <p className="text-fg truncate">{ev.title}</p>
                  </div>
                ))
              )}
            </div>
          </div>

          {(activeIncidentsQuery.data?.content ?? []).length > 0 && (
            <div className="pt-3 border-t border-border space-y-2">
              <div className="flex items-center justify-between">
                <p className="text-xs font-semibold text-muted">Recent Incidents</p>
                <Link to={buildProjectPath(projectId, 'incidents')} className="text-[11px] text-fg underline-offset-2 hover:underline">
                  View all
                </Link>
              </div>
              <div className="space-y-1.5">
                {activeIncidentsQuery.data!.content.slice(0, 4).map((inc) => (
                  <Link
                    key={inc.id}
                    to={buildProjectPath(projectId, `incidents/${inc.id}`)}
                    className="flex items-center justify-between gap-2 rounded px-2 py-1.5 hover:bg-elevated text-xs border border-transparent hover:border-border"
                  >
                    <span className="truncate font-medium">
                      <span className="font-mono text-fg mr-1.5">{inc.reference}</span>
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
