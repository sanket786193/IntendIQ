import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { useProject } from '@/context/ProjectContext';
import { dashboardApi } from '@/lib/endpoints';
import { Card, formatDurationSeconds } from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, LoadingPanel } from '@/components/ui/DataState';

export function AnalyticsPage() {
  const { activeProjectId } = useProject();
  const [range, setRange] = useState<'24H' | '7D' | '30D'>('30D');

  const responseQuery = useQuery({
    queryKey: ['dashboard', activeProjectId, 'response-metrics', range],
    queryFn: () => dashboardApi.responseMetrics(activeProjectId!, range),
    enabled: Boolean(activeProjectId),
  });

  const aiQuery = useQuery({
    queryKey: ['dashboard', activeProjectId, 'ai-summary', range],
    queryFn: () => dashboardApi.aiSummary(activeProjectId!, range),
    enabled: Boolean(activeProjectId),
  });

  if (!activeProjectId) return <EmptyPanel title="No project selected" description="Select a project first." />;
  if (responseQuery.isLoading || aiQuery.isLoading) return <LoadingPanel label="Computing SRE & AI analytics..." />;
  if (responseQuery.isError) return <ErrorPanel message={(responseQuery.error as Error).message} />;

  const rm = responseQuery.data!;
  const ai = aiQuery.data;

  const severityChartData = Object.entries(rm.incidentsBySeverity || {}).map(([name, count]) => ({ name, count }));
  const slaBuckets = [
    { bucket: 'Ack <5m', count: rm.acknowledgedUnder5m },
    { bucket: 'Ack 5-15m', count: rm.acknowledged5mTo15m },
    { bucket: 'Ack >15m', count: rm.acknowledgedOver15m },
    { bucket: 'Res <30m', count: rm.resolvedUnder30m },
    { bucket: 'Res 30m-2h', count: rm.resolved30mTo2h },
    { bucket: 'Res >2h', count: rm.resolvedOver2h },
  ];

  return (
    <div className="space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-xl font-bold tracking-tight">SRE Response & AI Effectiveness Analytics</h1>
          <p className="text-xs text-muted">MTTD / MTTA / MTTR / MTTM benchmarks, SLA buckets & token cost telemetry</p>
        </div>
        <div className="flex gap-1 rounded border border-border bg-surface p-1">
          {(['24H', '7D', '30D'] as const).map((r) => (
            <button
              key={r}
              type="button"
              onClick={() => setRange(r)}
              className={`rounded px-2.5 py-1 text-xs font-semibold ${range === r ? 'bg-blue-600 text-white' : 'text-muted'}`}
            >
              {r}
            </button>
          ))}
        </div>
      </div>

      <div className="grid grid-cols-2 lg:grid-cols-5 gap-3">
        <Card>
          <p className="text-xs text-muted">MTTD</p>
          <p className="text-xl font-bold mt-1 tabular-nums">{formatDurationSeconds(rm.mttdSeconds)}</p>
        </Card>
        <Card>
          <p className="text-xs text-muted">MTTA</p>
          <p className="text-xl font-bold mt-1 tabular-nums">{formatDurationSeconds(rm.mttaSeconds)}</p>
        </Card>
        <Card>
          <p className="text-xs text-muted">MTTM</p>
          <p className="text-xl font-bold mt-1 tabular-nums">{formatDurationSeconds(rm.mttmSeconds)}</p>
        </Card>
        <Card>
          <p className="text-xs text-muted">MTTR</p>
          <p className="text-xl font-bold mt-1 tabular-nums">{formatDurationSeconds(rm.mttrSeconds)}</p>
        </Card>
        <Card>
          <p className="text-xs text-muted">Recurrence Rate</p>
          <p className="text-xl font-bold mt-1 tabular-nums">
            {rm.recurrenceRatePercent !== undefined && rm.recurrenceRatePercent !== null
              ? `${rm.recurrenceRatePercent.toFixed(1)}%`
              : '0.0%'}
          </p>
        </Card>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
        <Card>
          <h2 className="text-sm font-semibold mb-3">Incidents by Severity</h2>
          <div className="h-60">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={severityChartData}>
                <CartesianGrid strokeDasharray="3 3" stroke="#243044" />
                <XAxis dataKey="name" tick={{ fontSize: 11, fill: '#9CA3AF' }} />
                <YAxis allowDecimals={false} tick={{ fontSize: 11, fill: '#9CA3AF' }} />
                <Tooltip contentStyle={{ backgroundColor: '#111827', borderColor: '#243044', fontSize: 12 }} />
                <Bar dataKey="count" fill="#3B82F6" radius={[4, 4, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </Card>

        <Card>
          <h2 className="text-sm font-semibold mb-3">Response Time SLA Distribution</h2>
          <div className="h-60">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={slaBuckets}>
                <CartesianGrid strokeDasharray="3 3" stroke="#243044" />
                <XAxis dataKey="bucket" tick={{ fontSize: 11, fill: '#9CA3AF' }} />
                <YAxis allowDecimals={false} tick={{ fontSize: 11, fill: '#9CA3AF' }} />
                <Tooltip contentStyle={{ backgroundColor: '#111827', borderColor: '#243044', fontSize: 12 }} />
                <Bar dataKey="count" fill="#10B981" radius={[4, 4, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </Card>
      </div>

      {ai && (
        <Card>
          <h2 className="text-sm font-semibold mb-3">AI & RAG Knowledge Telemetry ({range})</h2>
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 text-xs">
            <div>
              <p className="text-muted">Completed / Failed Jobs</p>
              <p className="text-lg font-bold tabular-nums mt-0.5">
                {ai.completedJobs} / <span className="text-red-400">{ai.failedJobs}</span>
              </p>
            </div>
            <div>
              <p className="text-muted">Total Tokens (Cost USD)</p>
              <p className="text-lg font-bold tabular-nums mt-0.5">
                {ai.totalTokens.toLocaleString()} (${Number(ai.estimatedCostUsd ?? 0).toFixed(4)})
              </p>
            </div>
            <div>
              <p className="text-muted">Analyst Feedback</p>
              <p className="text-lg font-bold tabular-nums mt-0.5">
                <span className="text-emerald-400">{ai.helpfulFeedbackCount} Helpful</span> &bull;{' '}
                <span className="text-amber-400">{ai.incorrectFeedbackCount} Incorrect</span>
              </p>
            </div>
            <div>
              <p className="text-muted">RAG Grounded Citations</p>
              <p className="text-lg font-bold tabular-nums mt-0.5">{ai.retrievalCitationsCount}</p>
            </div>
          </div>
        </Card>
      )}
    </div>
  );
}
