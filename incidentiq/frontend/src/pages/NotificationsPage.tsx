import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { Bell, CheckCheck, RefreshCw, ShieldAlert, Trash2, Webhook } from 'lucide-react';
import { useProject } from '@/context/ProjectContext';
import { notificationApi } from '@/lib/endpoints';
import { Card, SeverityBadge, StatusBadge, formatDateTime } from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, LoadingPanel } from '@/components/ui/DataState';
import { ApiError } from '@/lib/apiClient';

export function NotificationsPage() {
  const { activeProjectId, activeProject } = useProject();
  const queryClient = useQueryClient();
  const isMaintainer = activeProject?.currentUserRole === 'OWNER' || activeProject?.currentUserRole === 'MAINTAINER';

  const [tab, setTab] = useState<'inbox' | 'preferences' | 'integrations'>('inbox');
  const [statusFilter, setStatusFilter] = useState<'ALL' | 'UNREAD'>('ALL');
  const [error, setError] = useState<string | null>(null);

  // Preferences form state
  const [channels, setChannels] = useState<Array<'IN_APP' | 'EMAIL'>>(['IN_APP', 'EMAIL']);
  const [minSeverity, setMinSeverity] = useState<'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL'>('LOW');
  const [quietEnabled, setQuietEnabled] = useState(false);
  const [quietStart, setQuietStart] = useState('22:00');
  const [quietEnd, setQuietEnd] = useState('07:00');
  const [timezoneId, setTimezoneId] = useState('UTC');
  const [criticalBypass, setCriticalBypass] = useState(true);

  // Integration form state
  const [intChannel, setIntChannel] = useState<'WEBHOOK' | 'SLACK'>('WEBHOOK');
  const [intName, setIntName] = useState('');
  const [intUrl, setIntUrl] = useState('');
  const [intSecret, setIntSecret] = useState('');

  const inboxQuery = useQuery({
    queryKey: ['notifications', 'inbox', activeProjectId, statusFilter],
    queryFn: () => notificationApi.listInbox(undefined, statusFilter === 'UNREAD' ? 'UNREAD' : undefined),
  });

  const prefQuery = useQuery({
    queryKey: ['notifications', 'prefs', activeProjectId],
    queryFn: () => notificationApi.getPreferences(activeProjectId ?? undefined),
  });

  useEffect(() => {
    if (prefQuery.data) {
      const ch = prefQuery.data.enabledChannels.filter((c): c is 'IN_APP' | 'EMAIL' => c === 'IN_APP' || c === 'EMAIL');
      setChannels(ch.length ? ch : ['IN_APP']);
      setMinSeverity(prefQuery.data.minimumSeverity);
      setQuietEnabled(prefQuery.data.quietHoursEnabled);
      setQuietStart(prefQuery.data.quietHoursStart || '22:00');
      setQuietEnd(prefQuery.data.quietHoursEnd || '07:00');
      setTimezoneId(prefQuery.data.timezoneId || 'UTC');
      setCriticalBypass(prefQuery.data.criticalBypassQuietHours);
    }
  }, [prefQuery.data]);

  const integrationsQuery = useQuery({
    queryKey: ['notifications', 'integrations', activeProjectId],
    queryFn: () => notificationApi.listIntegrations(activeProjectId!),
    enabled: Boolean(activeProjectId && isMaintainer && tab === 'integrations'),
  });

  const deliveriesQuery = useQuery({
    queryKey: ['notifications', 'deliveries', activeProjectId],
    queryFn: () => notificationApi.listDeliveries(activeProjectId!),
    enabled: Boolean(activeProjectId && isMaintainer && tab === 'integrations'),
  });

  const markReadMut = useMutation({
    mutationFn: (id: string) => notificationApi.markRead(id),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['notifications'] }),
  });

  const markAllReadMut = useMutation({
    mutationFn: () => notificationApi.markAllRead(),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['notifications'] }),
  });

  const savePrefMut = useMutation({
    mutationFn: () =>
      notificationApi.updatePreferences(activeProjectId ?? undefined, {
        enabledChannels: channels,
        subscribedEventTypes: prefQuery.data?.subscribedEventTypes,
        minimumSeverity: minSeverity,
        quietHoursEnabled: quietEnabled,
        quietHoursStart: quietStart,
        quietHoursEnd: quietEnd,
        timezoneId,
        criticalBypassQuietHours: criticalBypass,
      }),
    onSuccess: () => {
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['notifications', 'prefs'] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Failed to save preferences'),
  });

  const createIntMut = useMutation({
    mutationFn: () =>
      notificationApi.createIntegration(activeProjectId!, {
        channelType: intChannel,
        name: intName,
        targetUrl: intUrl,
        signingSecret: intChannel === 'WEBHOOK' ? intSecret : undefined,
        subscribedEventTypes: ['INCIDENT_CREATED', 'INCIDENT_RESOLVED', 'ANALYSIS_COMPLETED'],
        minimumSeverity: 'HIGH',
        enabled: true,
      }),
    onSuccess: () => {
      setIntName('');
      setIntUrl('');
      setIntSecret('');
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['notifications', 'integrations', activeProjectId] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Integration rejected'),
  });

  const deleteIntMut = useMutation({
    mutationFn: (id: string) => notificationApi.deleteIntegration(activeProjectId!, id),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['notifications', 'integrations', activeProjectId] }),
  });

  const retryDeliveryMut = useMutation({
    mutationFn: (id: string) => notificationApi.retryDelivery(activeProjectId!, id),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['notifications', 'deliveries', activeProjectId] }),
  });

  return (
    <div className="space-y-5">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h1 className="text-xl font-bold tracking-tight">Notification Center & Alert Channels</h1>
          <p className="text-xs text-muted">In-app inbox, quiet hours, HMAC-SHA-256 webhooks, Slack & delivery audit trail</p>
        </div>

        <div className="flex gap-1 rounded-lg border border-border bg-surface p-1 text-xs">
          <button
            type="button"
            onClick={() => setTab('inbox')}
            className={`rounded px-3 py-1.5 font-medium ${tab === 'inbox' ? 'bg-blue-600 text-white' : 'text-muted'}`}
          >
            Inbox
          </button>
          <button
            type="button"
            onClick={() => setTab('preferences')}
            className={`rounded px-3 py-1.5 font-medium ${tab === 'preferences' ? 'bg-blue-600 text-white' : 'text-muted'}`}
          >
            Preferences & Quiet Hours
          </button>
          {isMaintainer && (
            <button
              type="button"
              onClick={() => setTab('integrations')}
              className={`rounded px-3 py-1.5 font-medium ${tab === 'integrations' ? 'bg-blue-600 text-white' : 'text-muted'}`}
            >
              Webhooks & Deliveries
            </button>
          )}
        </div>
      </div>

      {error && <ErrorPanel message={error} />}

      {tab === 'inbox' && (
        <div className="space-y-3">
          <div className="flex items-center justify-between">
            <div className="flex gap-2">
              {(['ALL', 'UNREAD'] as const).map((f) => (
                <button
                  key={f}
                  type="button"
                  onClick={() => setStatusFilter(f)}
                  className={`rounded border px-3 py-1 text-xs ${
                    statusFilter === f ? 'border-blue-500 bg-blue-500/15 text-blue-300' : 'border-border text-muted'
                  }`}
                >
                  {f}
                </button>
              ))}
            </div>
            <button
              type="button"
              onClick={() => markAllReadMut.mutate()}
              className="inline-flex items-center gap-1.5 rounded border border-border bg-surface px-3 py-1 text-xs hover:bg-elevated"
            >
              <CheckCheck className="h-3.5 w-3.5 text-emerald-400" /> Mark All Read
            </button>
          </div>

          {inboxQuery.isLoading ? (
            <LoadingPanel label="Loading notifications..." />
          ) : (inboxQuery.data?.content ?? []).length === 0 ? (
            <EmptyPanel title="Inbox clear" description="No notifications match your current filter." />
          ) : (
            <div className="space-y-2">
              {inboxQuery.data!.content.map((n) => (
                <Card
                  key={n.id}
                  className={`flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 ${
                    n.readStatus === 'UNREAD' ? 'border-blue-500/40' : 'opacity-80'
                  }`}
                >
                  <div className="space-y-1">
                    <div className="flex items-center gap-2">
                      <Bell className="h-3.5 w-3.5 text-blue-400" aria-hidden="true" />
                      <SeverityBadge severity={n.severity} />
                      <span className="font-mono text-[11px] text-muted">{n.eventType}</span>
                      <StatusBadge status={n.readStatus} />
                    </div>
                    <p className="text-sm font-semibold">{n.title}</p>
                    <p className="text-xs text-muted">{n.summary}</p>
                    <p className="text-[11px] text-muted">{formatDateTime(n.createdAt)}</p>
                  </div>
                  <div className="flex items-center gap-2 shrink-0">
                    <Link
                      to={n.incidentId ? `/incidents/${n.incidentId}` : '/knowledge'}
                      className="rounded border border-border px-2.5 py-1 text-xs hover:bg-elevated"
                    >
                      Inspect
                    </Link>
                    {n.readStatus === 'UNREAD' && (
                      <button
                        type="button"
                        onClick={() => markReadMut.mutate(n.id)}
                        className="rounded bg-blue-600 hover:bg-blue-500 px-2.5 py-1 text-xs font-semibold text-white"
                      >
                        Mark Read
                      </button>
                    )}
                  </div>
                </Card>
              ))}
            </div>
          )}
        </div>
      )}

      {tab === 'preferences' && (
        <Card>
          <h2 className="text-sm font-semibold mb-4">
            Alert Routing & Quiet Hours ({activeProject ? `Project: ${activeProject.name}` : 'Global'})
          </h2>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              savePrefMut.mutate();
            }}
            className="space-y-4 max-w-lg text-xs"
          >
            <div>
              <p className="font-medium text-muted mb-2">Enabled Channels</p>
              <div className="flex gap-4">
                {(['IN_APP', 'EMAIL'] as const).map((ch) => (
                  <label key={ch} className="inline-flex items-center gap-2">
                    <input
                      type="checkbox"
                      checked={channels.includes(ch)}
                      onChange={(e) =>
                        setChannels((prev) => (e.target.checked ? [...prev, ch] : prev.filter((x) => x !== ch)))
                      }
                    />
                    <span>{ch}</span>
                  </label>
                ))}
              </div>
            </div>

            <div>
              <label htmlFor="pref-min-sev" className="block font-medium text-muted mb-1">
                Minimum Severity
              </label>
              <select
                id="pref-min-sev"
                value={minSeverity}
                onChange={(e) => setMinSeverity(e.target.value as 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL')}
                className="w-full rounded border border-border bg-canvas px-3 py-1.5"
              >
                <option value="LOW">LOW (All alerts)</option>
                <option value="MEDIUM">MEDIUM</option>
                <option value="HIGH">HIGH</option>
                <option value="CRITICAL">CRITICAL only</option>
              </select>
            </div>

            <div className="rounded border border-border bg-canvas p-3 space-y-3">
              <label className="inline-flex items-center gap-2 font-semibold">
                <input
                  type="checkbox"
                  checked={quietEnabled}
                  onChange={(e) => setQuietEnabled(e.target.checked)}
                />
                <span>Enable Quiet Hours (pauses external email alerts; midnight crossing supported)</span>
              </label>

              {quietEnabled && (
                <div className="grid grid-cols-3 gap-2">
                  <div>
                    <label htmlFor="qh-start" className="block text-muted mb-1">Start (HH:mm)</label>
                    <input
                      id="qh-start"
                      value={quietStart}
                      onChange={(e) => setQuietStart(e.target.value)}
                      className="w-full rounded border border-border bg-surface px-2 py-1 font-mono"
                    />
                  </div>
                  <div>
                    <label htmlFor="qh-end" className="block text-muted mb-1">End (HH:mm)</label>
                    <input
                      id="qh-end"
                      value={quietEnd}
                      onChange={(e) => setQuietEnd(e.target.value)}
                      className="w-full rounded border border-border bg-surface px-2 py-1 font-mono"
                    />
                  </div>
                  <div>
                    <label htmlFor="qh-tz" className="block text-muted mb-1">Timezone</label>
                    <input
                      id="qh-tz"
                      value={timezoneId}
                      onChange={(e) => setTimezoneId(e.target.value)}
                      className="w-full rounded border border-border bg-surface px-2 py-1 font-mono"
                    />
                  </div>
                </div>
              )}

              <label className="inline-flex items-center gap-2 text-muted">
                <input
                  type="checkbox"
                  checked={criticalBypass}
                  onChange={(e) => setCriticalBypass(e.target.checked)}
                />
                <span>Allow CRITICAL incidents to bypass quiet hours</span>
              </label>
            </div>

            <button
              type="submit"
              disabled={savePrefMut.isPending}
              className="rounded bg-blue-600 hover:bg-blue-500 px-4 py-2 font-semibold text-white"
            >
              {savePrefMut.isPending ? 'Saving...' : 'Save Preferences'}
            </button>
          </form>
        </Card>
      )}

      {tab === 'integrations' && isMaintainer && activeProjectId && (
        <div className="space-y-4">
          <Card className="space-y-3">
            <h2 className="text-sm font-semibold flex items-center gap-2">
              <Webhook className="h-4 w-4 text-blue-400" />
              Add Signed Webhook or Slack Integration
            </h2>
            <p className="text-xs text-muted flex items-center gap-1.5">
              <ShieldAlert className="h-3.5 w-3.5 text-amber-400" />
              SSRF Guard enabled: HTTPS required; private/loopback/metadata IP targets are blocked cleanly. Secrets are encrypted at rest and never returned.
            </p>
            <form
              onSubmit={(e) => {
                e.preventDefault();
                createIntMut.mutate();
              }}
              className="grid grid-cols-1 sm:grid-cols-4 gap-2 text-xs"
            >
              <select
                aria-label="Integration channel"
                value={intChannel}
                onChange={(e) => setIntChannel(e.target.value as 'WEBHOOK' | 'SLACK')}
                className="rounded border border-border bg-canvas px-2.5 py-1.5"
              >
                <option value="WEBHOOK">WEBHOOK (HMAC-SHA256)</option>
                <option value="SLACK">SLACK Webhook</option>
              </select>
              <input
                required
                aria-label="Integration name"
                value={intName}
                onChange={(e) => setIntName(e.target.value)}
                placeholder="Name (e.g., OnCall Pager)"
                className="rounded border border-border bg-canvas px-2.5 py-1.5"
              />
              <input
                required
                aria-label="Target HTTPS URL"
                value={intUrl}
                onChange={(e) => setIntUrl(e.target.value)}
                placeholder="https://hooks.example.com/..."
                className="rounded border border-border bg-canvas px-2.5 py-1.5"
              />
              {intChannel === 'WEBHOOK' ? (
                <input
                  required
                  aria-label="HMAC signing secret"
                  type="password"
                  value={intSecret}
                  onChange={(e) => setIntSecret(e.target.value)}
                  placeholder="Signing secret..."
                  className="rounded border border-border bg-canvas px-2.5 py-1.5"
                />
              ) : (
                <div />
              )}
              <div className="sm:col-span-4 flex justify-end">
                <button
                  type="submit"
                  disabled={createIntMut.isPending}
                  className="rounded bg-blue-600 hover:bg-blue-500 px-3 py-1.5 font-semibold text-white"
                >
                  Save Integration
                </button>
              </div>
            </form>

            <div className="space-y-2 pt-2">
              {(integrationsQuery.data ?? []).map((i) => (
                <div key={i.id} className="flex items-center justify-between rounded border border-border bg-canvas p-2.5 text-xs">
                  <div>
                    <span className="font-semibold">{i.name}</span>{' '}
                    <span className="font-mono text-muted">({i.channelType} &bull; {i.maskedTargetUrl})</span>
                  </div>
                  <button
                    type="button"
                    onClick={() => deleteIntMut.mutate(i.id)}
                    aria-label={`Delete ${i.name}`}
                    className="rounded border border-border p-1 text-red-400 hover:bg-red-500/15"
                  >
                    <Trash2 className="h-3.5 w-3.5" />
                  </button>
                </div>
              ))}
            </div>
          </Card>

          <Card>
            <h2 className="text-sm font-semibold mb-3">Notification Delivery Audit Log</h2>
            {(deliveriesQuery.data?.content ?? []).length === 0 ? (
              <p className="text-xs text-muted">No deliveries queued yet.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="border-b border-border text-muted uppercase">
                    <tr>
                      <th className="py-2 pr-3">Channel</th>
                      <th className="py-2 pr-3">Destination</th>
                      <th className="py-2 pr-3">Event</th>
                      <th className="py-2 pr-3">Status</th>
                      <th className="py-2 pr-3">Attempts</th>
                      <th className="py-2">Action</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-border">
                    {deliveriesQuery.data!.content.map((d) => (
                      <tr key={d.id}>
                        <td className="py-2 pr-3 font-mono">{d.channelType}</td>
                        <td className="py-2 pr-3 text-muted">{d.destinationMasked}</td>
                        <td className="py-2 pr-3">{d.eventType}</td>
                        <td className="py-2 pr-3"><StatusBadge status={d.status} /></td>
                        <td className="py-2 pr-3 tabular-nums">{d.attemptCount}/{d.maxAttempts}</td>
                        <td className="py-2">
                          {(d.status === 'FAILED' || d.status === 'DEAD_LETTER') && (
                            <button
                              type="button"
                              onClick={() => retryDeliveryMut.mutate(d.id)}
                              className="inline-flex items-center gap-1 rounded border border-border px-2 py-0.5 hover:bg-elevated"
                            >
                              <RefreshCw className="h-3 w-3" /> Retry
                            </button>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Card>
        </div>
      )}
    </div>
  );
}
