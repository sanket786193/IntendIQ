import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { useProject } from '@/context/ProjectContext';
import { useTheme } from '@/context/ThemeContext';
import { dashboardApi, incidentApi } from '@/lib/endpoints';
import { Card, MetricCard, formatDurationSeconds } from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, LoadingPanel, PageHeader } from '@/components/ui/DataState';
import { ChartContainer } from '@/shared/components/ChartContainer';
import { useResolvedProjectId } from '@/shared/hooks/useProjectPath';
import { getMonochromeChartTheme } from '@/shared/utils/chartTheme';

export function AnalyticsPage() {
  const { activeProject } = useProject();
  const { resolvedScheme } = useTheme();
  const chart = getMonochromeChartTheme(resolvedScheme);
  const projectId = useResolvedProjectId();
  const [range, setRange] = useState<'24H' | '7D' | '30D'>('30D');

  const canViewAi = ['OWNER', 'MAINTAINER'].includes(activeProject?.currentUserRole || '');

  const statsQuery = useQuery({
    queryKey: ['incidents', projectId, 'statistics', range],
    enabled: Boolean(projectId),
    queryFn: () => {
      const days = { '24H': 1, '7D': 7, '30D': 30 }[range];
      return incidentApi.statistics(
        projectId!,
        new Date(Date.now() - days * 86_400_000).toISOString(),
        new Date().toISOString(),
      );
    },
  });

  const responseQuery = useQuery({
    queryKey: ['dashboard', projectId, 'response-metrics', range],
    queryFn: () => dashboardApi.responseMetrics(projectId!, range),
    enabled: Boolean(projectId),
  });

  const aiQuery = useQuery({
    queryKey: ['dashboard', projectId, 'ai-summary', range],
    queryFn: () => dashboardApi.aiSummary(projectId!, range),
    enabled: Boolean(projectId) && canViewAi,
  });

  if (!projectId) {
    return <EmptyPanel title="No project selected" description="Select a project first." />;
  }
  if (responseQuery.isLoading || (canViewAi && aiQuery.isLoading)) {
    return <LoadingPanel label="Computing SRE & AI analytics..." />;
  }
  if (responseQuery.isError) {
    return (
      <ErrorPanel
        message={(responseQuery.error as Error).message}
        onRetry={() => void responseQuery.refetch()}
      />
    );
  }

  const rm = responseQuery.data!;
  const ai = aiQuery.data;

  const severityChartData = Object.entries(rm.incidentsBySeverity || {}).map(([name, count]) => ({
    name,
    count,
  }));

  const slaBuckets = [
    { bucket: 'Ack <5m', count: rm.acknowledgedUnder5m },
    { bucket: 'Ack 5-15m', count: rm.acknowledged5mTo15m },
    { bucket: 'Ack >15m', count: rm.acknowledgedOver15m },
    { bucket: 'Res <30m', count: rm.resolvedUnder30m },
    { bucket: 'Res 30m-2h', count: rm.resolved30mTo2h },
    { bucket: 'Res >2h', count: rm.resolvedOver2h },
  ];

  return (
    <div className="space-y-5">
      <PageHeader
        title="SRE Response & AI Analytics"
        subtitle="MTTD / MTTA / MTTM / MTTR benchmarks, response distributions & AI investigation efficacy"
        actions={
          <div className="flex gap-1 rounded border border-border bg-surface p-1">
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
        }
      />

      <div className="grid grid-cols-2 lg:grid-cols-5 gap-3">
        <MetricCard label="MTTD (Detect)" value={formatDurationSeconds(rm.mttdSeconds)} />
        <MetricCard label="MTTA (Acknowledge)" value={formatDurationSeconds(rm.mttaSeconds)} />
        <MetricCard label="MTTM (Mitigate)" value={formatDurationSeconds(rm.mttmSeconds)} />
        <MetricCard label="MTTR (Resolve)" value={formatDurationSeconds(rm.mttrSeconds)} tone="success" />
        <MetricCard
          label="Recurrence Rate"
          value={
            rm.recurrenceRatePercent !== undefined && rm.recurrenceRatePercent !== null
              ? `${rm.recurrenceRatePercent.toFixed(1)}%`
              : '0.0%'
          }
          tone={(rm.recurrenceRatePercent ?? 0) > 10 ? 'critical' : 'default'}
        />
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <ChartContainer
          title="Incidents by Severity"
          subtitle={`Range: ${range}`}
          unit="incidents"
          empty={severityChartData.length === 0}
          tableColumns={['Severity', 'Count']}
          tableRows={severityChartData.map((r) => [r.name, r.count])}
        >
          <ResponsiveContainer width="100%" height="100%">
            <BarChart data={severityChartData}>
              <CartesianGrid strokeDasharray="3 3" stroke={chart.grid} vertical={false} />
              <XAxis dataKey="name" tick={{ fontSize: 11, fill: chart.axis }} stroke={chart.grid} />
              <YAxis allowDecimals={false} tick={{ fontSize: 11, fill: chart.axis }} stroke={chart.grid} />
              <Tooltip contentStyle={chart.tooltipStyle} />
              <Bar dataKey="count" name="Incidents" fill={chart.seriesPrimary} radius={[3, 3, 0, 0]} />
            </BarChart>
          </ResponsiveContainer>
        </ChartContainer>

        <ChartContainer
          title="Response Time SLA Distribution"
          subtitle={`Acknowledge & resolution intervals (${range})`}
          unit="incidents"
          tableColumns={['Response Bucket', 'Count']}
          tableRows={slaBuckets.map((b) => [b.bucket, b.count])}
        >
          <ResponsiveContainer width="100%" height="100%">
            <BarChart data={slaBuckets}>
              <CartesianGrid strokeDasharray="3 3" stroke={chart.grid} vertical={false} />
              <XAxis dataKey="bucket" tick={{ fontSize: 11, fill: chart.axis }} stroke={chart.grid} />
              <YAxis allowDecimals={false} tick={{ fontSize: 11, fill: chart.axis }} stroke={chart.grid} />
              <Tooltip contentStyle={chart.tooltipStyle} />
              <Bar dataKey="count" name="Incidents" fill={chart.seriesSecondary} radius={[3, 3, 0, 0]} />
            </BarChart>
          </ResponsiveContainer>
        </ChartContainer>
      </div>

      <Card>
        {statsQuery.isPending ? (
          <p className="text-xs text-muted">Loading breakdown by service and environment...</p>
        ) : statsQuery.error ? (
          <p role="alert" className="text-xs text-red-400">
            {(statsQuery.error as Error).message}
          </p>
        ) : (
          <div className="grid gap-4 md:grid-cols-3 text-xs">
            <div className="rounded border border-border bg-canvas p-3 space-y-1">
              <h2 className="text-sm font-semibold">Period Totals ({range})</h2>
              <p className="text-muted tabular-nums">
                Active: <strong className="text-fg">{statsQuery.data.activeIncidents}</strong> &bull; Resolved:{' '}
                <strong className="text-emerald-400">{statsQuery.data.resolvedIncidents}</strong> &bull; Reopened:{' '}
                <strong className="text-amber-400">{statsQuery.data.reopenedIncidents}</strong>
              </p>
            </div>
            <div className="rounded border border-border bg-canvas p-3 space-y-1.5">
              <h2 className="text-sm font-semibold">By Service</h2>
              {Object.entries(statsQuery.data.incidentsByService || {}).length === 0 ? (
                <p className="text-muted">No incidents recorded</p>
              ) : (
                Object.entries(statsQuery.data.incidentsByService || {}).map(([key, value]) => (
                  <div key={key} className="flex justify-between tabular-nums">
                    <span className="truncate font-mono">{key}</span>
                    <span className="font-semibold">{value}</span>
                  </div>
                ))
              )}
            </div>
            <div className="rounded border border-border bg-canvas p-3 space-y-1.5">
              <h2 className="text-sm font-semibold">By Environment</h2>
              {Object.entries(statsQuery.data.incidentsByEnvironment || {}).length === 0 ? (
                <p className="text-muted">No incidents recorded</p>
              ) : (
                Object.entries(statsQuery.data.incidentsByEnvironment || {}).map(([key, value]) => (
                  <div key={key} className="flex justify-between tabular-nums">
                    <span className="font-mono">{key}</span>
                    <span className="font-semibold">{value}</span>
                  </div>
                ))
              )}
            </div>
          </div>
        )}
      </Card>

      {aiQuery.error && <ErrorPanel message={(aiQuery.error as Error).message} />}

      {ai && (
        <Card className="space-y-3">
          <h2 className="text-sm font-semibold">AI & RAG Knowledge Telemetry ({range})</h2>
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
            <div className="rounded border border-border bg-canvas p-3">
              <p className="text-muted">Completed / Failed Jobs</p>
              <p className="text-lg font-bold tabular-nums mt-0.5">
                {ai.completedJobs} / <span className="text-red-400">{ai.failedJobs}</span>
              </p>
            </div>
            <div className="rounded border border-border bg-canvas p-3">
              <p className="text-muted">Total Tokens (Est. Cost)</p>
              <p className="text-lg font-bold tabular-nums mt-0.5">
                {ai.totalTokens.toLocaleString()} (
                {ai.estimatedCostUsd == null ? 'Unavailable' : `$${Number(ai.estimatedCostUsd).toFixed(4)}`}
                )
              </p>
            </div>
            <div className="rounded border border-border bg-canvas p-3">
              <p className="text-muted">Analyst Feedback</p>
              <p className="text-lg font-bold tabular-nums mt-0.5">
                <span className="text-emerald-400">{ai.helpfulFeedbackCount} Helpful</span> &bull;{' '}
                <span className="text-amber-400">{ai.incorrectFeedbackCount} Incorrect</span>
              </p>
            </div>
            <div className="rounded border border-border bg-canvas p-3">
              <p className="text-muted">RAG Citations Used</p>
              <p className="text-lg font-bold tabular-nums mt-0.5">{ai.retrievalCitationsCount}</p>
            </div>
          </div>
        </Card>
      )}
    </div>
  );
}
