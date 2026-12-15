import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { Bell, CheckCheck, RefreshCw, ShieldAlert, Trash2, Webhook } from 'lucide-react';
import { useProject } from '@/context/ProjectContext';
import { notificationApi } from '@/lib/endpoints';
import { ApiError } from '@/lib/apiClient';
import { Card, SeverityBadge, StatusBadge, formatDateTime } from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, LoadingPanel, PageHeader } from '@/components/ui/DataState';
import { ConfirmDialog } from '@/shared/components/ConfirmDialog';
import { JsonViewer } from '@/shared/components/JsonViewer';
import { buildProjectPath, useResolvedProjectId } from '@/shared/hooks/useProjectPath';

export function NotificationsPage({ integrations = false }: { integrations?: boolean }) {
  const { activeProject } = useProject();
  const projectId = useResolvedProjectId();
  const queryClient = useQueryClient();
  const isMaintainer =
    activeProject?.currentUserRole === 'OWNER' || activeProject?.currentUserRole === 'MAINTAINER';

  const [category, setCategory] = useState('');
  const [tab, setTab] = useState<'inbox' | 'preferences' | 'integrations'>(
    integrations ? 'integrations' : 'inbox',
  );
  const [statusFilter, setStatusFilter] = useState<'ALL' | 'UNREAD'>('ALL');
  const [error, setError] = useState<string | null>(null);

  const [channels, setChannels] = useState<Array<'IN_APP' | 'EMAIL'>>(['IN_APP', 'EMAIL']);
  const [minSeverity, setMinSeverity] = useState<'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL'>('LOW');
  const [quietEnabled, setQuietEnabled] = useState(false);
  const [quietStart, setQuietStart] = useState('22:00');
  const [quietEnd, setQuietEnd] = useState('07:00');
  const [timezoneId, setTimezoneId] = useState('UTC');
  const [criticalBypass, setCriticalBypass] = useState(true);

  const [intChannel, setIntChannel] = useState<'WEBHOOK' | 'SLACK'>('WEBHOOK');
  const [intName, setIntName] = useState('');
  const [intUrl, setIntUrl] = useState('');
  const [intSecret, setIntSecret] = useState('');

  const [toggleTarget, setToggleTarget] = useState<{ id: string; enabled: boolean; version: number } | null>(null);
  const [deleteTargetId, setDeleteTargetId] = useState<string | null>(null);
  const [selectedDeliveryId, setSelectedDeliveryId] = useState<string | null>(null);

  const inboxQuery = useQuery({
    refetchInterval: tab === 'inbox' ? 15000 : false,
    queryKey: ['notifications', 'inbox', projectId, statusFilter],
    queryFn: () =>
      notificationApi.listInbox(
        projectId ?? undefined,
        statusFilter === 'UNREAD' ? 'UNREAD' : undefined,
      ),
  });

  const prefQuery = useQuery({
    queryKey: ['notifications', 'prefs', projectId],
    queryFn: () => notificationApi.getPreferences(projectId ?? undefined),
  });

  useEffect(() => {
    if (prefQuery.data) {
      const ch = prefQuery.data.enabledChannels.filter(
        (c): c is 'IN_APP' | 'EMAIL' => c === 'IN_APP' || c === 'EMAIL',
      );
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
    queryKey: ['notifications', 'integrations', projectId],
    queryFn: () => notificationApi.listIntegrations(projectId!),
    enabled: Boolean(projectId && isMaintainer && tab === 'integrations'),
  });

  const deliveriesQuery = useQuery({
    queryKey: ['notifications', 'deliveries', projectId],
    queryFn: () => notificationApi.listDeliveries(projectId!),
    enabled: Boolean(projectId && isMaintainer && tab === 'integrations'),
  });

  const deliveryDetailQuery = useQuery({
    queryKey: ['notifications', 'delivery-detail', projectId, selectedDeliveryId],
    queryFn: () => notificationApi.getDeliveryDetails(projectId!, selectedDeliveryId!),
    enabled: Boolean(projectId && selectedDeliveryId),
  });

  const markReadMut = useMutation({
    mutationFn: (id: string) => notificationApi.markRead(id),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['notifications'] }),
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Failed to mark read'),
  });

  const markAllReadMut = useMutation({
    mutationFn: () => notificationApi.markAllRead(projectId ?? undefined),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['notifications'] }),
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Failed to mark all read'),
  });

  const savePrefMut = useMutation({
    mutationFn: () =>
      notificationApi.updatePreferences(projectId ?? undefined, {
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
      notificationApi.createIntegration(projectId!, {
        channelType: intChannel,
        name: intName.trim(),
        targetUrl: intUrl.trim(),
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
      void queryClient.invalidateQueries({ queryKey: ['notifications', 'integrations', projectId] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Integration rejected'),
  });

  const toggleIntMut = useMutation({
    mutationFn: (target: { id: string; enabled: boolean; version: number }) =>
      notificationApi.updateIntegration(projectId!, target.id, {
        enabled: target.enabled,
        expectedVersion: target.version,
      }),
    onSuccess: () => {
      setToggleTarget(null);
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['notifications', 'integrations', projectId] });
    },
    onError: (err) => {
      setToggleTarget(null);
      setError(err instanceof ApiError ? err.message : 'Failed to update integration');
    },
  });

  const deleteIntMut = useMutation({
    mutationFn: (id: string) => notificationApi.deleteIntegration(projectId!, id),
    onSuccess: () => {
      setDeleteTargetId(null);
      void queryClient.invalidateQueries({ queryKey: ['notifications', 'integrations', projectId] });
    },
    onError: (err) => {
      setDeleteTargetId(null);
      setError(err instanceof ApiError ? err.message : 'Delete failed');
    },
  });

  const retryDeliveryMut = useMutation({
    mutationFn: (id: string) => notificationApi.retryDelivery(projectId!, id),
    onSuccess: () => {
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['notifications', 'deliveries', projectId] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Delivery retry failed'),
  });

  return (
    <div className="space-y-5">
      <PageHeader
        title={integrations ? 'Webhook & Slack Integrations' : 'Notification Center & Alert Channels'}
        subtitle="In-app inbox, quiet hours, HMAC-SHA-256 webhooks, Slack & delivery audit trail"
        actions={
          <div className="flex gap-1 rounded-lg border border-border bg-surface p-1 text-xs">
            <button
              type="button"
              onClick={() => setTab('inbox')}
              className={`rounded px-3 py-1.5 font-medium transition-colors duration-150 ${tab === 'inbox' ? 'bg-primary text-primary-fg' : 'text-muted hover:text-fg'}`}
            >
              Inbox
            </button>
            <button
              type="button"
              onClick={() => setTab('preferences')}
              className={`rounded px-3 py-1.5 font-medium transition-colors duration-150 ${tab === 'preferences' ? 'bg-primary text-primary-fg' : 'text-muted hover:text-fg'}`}
            >
              Preferences & Quiet Hours
            </button>
            {isMaintainer && (
              <button
                type="button"
                onClick={() => setTab('integrations')}
                className={`rounded px-3 py-1.5 font-medium transition-colors duration-150 ${tab === 'integrations' ? 'bg-primary text-primary-fg' : 'text-muted hover:text-fg'}`}
              >
                Webhooks & Deliveries
              </button>
            )}
          </div>
        }
      />

      {error && <ErrorPanel message={error} />}

      {tab === 'inbox' && (
        <div className="space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="toolbar">
              <select
                className="field w-auto text-xs"
                aria-label="Category on this page"
                value={category}
                onChange={(e) => setCategory(e.target.value)}
              >
                <option value="">All categories</option>
                {Array.from(new Set(inboxQuery.data?.content.map((n) => n.eventType))).map((t) => (
                  <option key={t} value={t}>
                    {t}
                  </option>
                ))}
              </select>
              {(['ALL', 'UNREAD'] as const).map((f) => (
                <button
                  key={f}
                  type="button"
                  onClick={() => setStatusFilter(f)}
                  className={statusFilter === f ? 'primary' : 'secondary'}
                >
                  {f}
                </button>
              ))}
            </div>
            <button
              type="button"
              disabled={markAllReadMut.isPending}
              onClick={() => markAllReadMut.mutate()}
              className="secondary"
            >
              <CheckCheck className="h-3.5 w-3.5 text-emerald-400" aria-hidden="true" />
              <span>Mark All Read</span>
            </button>
          </div>

          {inboxQuery.error ? (
            <ErrorPanel message={(inboxQuery.error as Error).message} />
          ) : inboxQuery.isLoading ? (
            <LoadingPanel label="Loading notifications..." />
          ) : (inboxQuery.data?.content ?? []).length === 0 ? (
            <EmptyPanel title="Inbox clear" description="No notifications match your current filter." />
          ) : (
            <div className="space-y-2">
              {inboxQuery.data!.content
                .filter((n) => !category || n.eventType === category)
                .map((n) => (
                  <Card
                    key={n.id}
                    className={`flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 ${
                      n.readStatus === 'UNREAD' ? 'border-border-strong' : 'opacity-85'
                    }`}
                  >
                    <div className="space-y-1">
                      <div className="flex flex-wrap items-center gap-2">
                        <Bell className="h-3.5 w-3.5 text-fg" aria-hidden="true" />
                        <SeverityBadge severity={n.severity} />
                        <span className="font-mono text-[11px] text-muted">{n.eventType}</span>
                        <StatusBadge status={n.readStatus} />
                      </div>
                      <p className="text-sm font-semibold">{n.title}</p>
                      <p className="text-xs text-muted">{n.summary}</p>
                      <p className="text-[11px] text-muted tabular-nums">{formatDateTime(n.createdAt)}</p>
                    </div>
                    <div className="flex items-center gap-2 shrink-0">
                      <Link
                        to={
                          n.incidentId
                            ? buildProjectPath(n.projectId || projectId, `incidents/${n.incidentId}`)
                            : buildProjectPath(n.projectId || projectId, 'knowledge')
                        }
                        className="secondary"
                      >
                        Inspect
                      </Link>
                      {n.readStatus === 'UNREAD' && (
                        <button type="button" onClick={() => markReadMut.mutate(n.id)} className="primary">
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
                        setChannels((prev) =>
                          e.target.checked ? [...prev, ch] : prev.filter((x) => x !== ch),
                        )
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
                className="field text-xs"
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
                    <label htmlFor="qh-start" className="block text-muted mb-1">
                      Start (HH:mm)
                    </label>
                    <input
                      id="qh-start"
                      value={quietStart}
                      onChange={(e) => setQuietStart(e.target.value)}
                      className="field font-mono text-xs"
                    />
                  </div>
                  <div>
                    <label htmlFor="qh-end" className="block text-muted mb-1">
                      End (HH:mm)
                    </label>
                    <input
                      id="qh-end"
                      value={quietEnd}
                      onChange={(e) => setQuietEnd(e.target.value)}
                      className="field font-mono text-xs"
                    />
                  </div>
                  <div>
                    <label htmlFor="qh-tz" className="block text-muted mb-1">
                      Timezone
                    </label>
                    <input
                      id="qh-tz"
                      value={timezoneId}
                      onChange={(e) => setTimezoneId(e.target.value)}
                      className="field font-mono text-xs"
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

            <button type="submit" disabled={savePrefMut.isPending} className="primary px-4 py-2">
              {savePrefMut.isPending ? 'Saving...' : 'Save Preferences'}
            </button>
          </form>
        </Card>
      )}

      {tab === 'integrations' && isMaintainer && projectId && (
        <div className="space-y-4">
          <Card className="space-y-3">
            <h2 className="text-sm font-semibold flex items-center gap-2">
              <Webhook className="h-4 w-4 text-fg" aria-hidden="true" />
              Add Signed Webhook or Slack Integration
            </h2>
            <p className="text-xs text-muted flex items-center gap-1.5">
              <ShieldAlert className="h-3.5 w-3.5 text-amber-400" aria-hidden="true" />
              SSRF Guard enabled: HTTPS required; private, loopback & cloud metadata IPs are blocked. Signing secrets are encrypted at rest and never returned.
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
                className="field text-xs"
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
                className="field text-xs"
              />
              <input
                required
                aria-label="Target HTTPS URL"
                value={intUrl}
                onChange={(e) => setIntUrl(e.target.value)}
                placeholder="https://hooks.example.com/..."
                className="field text-xs"
              />
              {intChannel === 'WEBHOOK' ? (
                <input
                  required
                  aria-label="HMAC signing secret"
                  type="password"
                  value={intSecret}
                  onChange={(e) => setIntSecret(e.target.value)}
                  placeholder="Signing secret..."
                  className="field text-xs"
                />
              ) : (
                <div />
              )}
              <div className="sm:col-span-4 flex justify-end">
                <button type="submit" disabled={createIntMut.isPending} className="primary">
                  Save Integration
                </button>
              </div>
            </form>

            <div className="space-y-2 pt-2">
              {(integrationsQuery.data ?? []).map((i) => (
                <div
                  key={i.id}
                  className="flex flex-wrap items-center justify-between gap-2 rounded border border-border bg-canvas p-3 text-xs"
                >
                  <div className="space-y-1">
                    <div className="flex items-center gap-2">
                      <span className="font-semibold">{i.name}</span>
                      <StatusBadge status={i.enabled ? 'ACTIVE' : 'DISABLED'} />
                    </div>
                    <p className="font-mono text-muted">
                      {i.channelType} &bull; {i.maskedTargetUrl} &bull; Signing secret{' '}
                      {i.signingSecretConfigured ? 'configured' : 'absent'}
                    </p>
                  </div>
                  <div className="flex items-center gap-2">
                    <button
                      type="button"
                      className="secondary"
                      disabled={toggleIntMut.isPending}
                      onClick={() => setToggleTarget({ id: i.id, enabled: !i.enabled, version: i.version })}
                    >
                      {i.enabled ? 'Disable' : 'Enable'}
                    </button>
                    <button
                      type="button"
                      onClick={() => setDeleteTargetId(i.id)}
                      aria-label={`Delete ${i.name}`}
                      className="rounded border border-red-500/40 p-1.5 text-red-400 hover:bg-red-500/15"
                    >
                      <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                    </button>
                  </div>
                </div>
              ))}
            </div>
          </Card>

          <Card className="space-y-3">
            <h2 className="text-sm font-semibold">Notification Delivery Audit Log</h2>
            {(deliveriesQuery.data?.content ?? []).length === 0 ? (
              <p className="text-xs text-muted">No deliveries queued yet.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead className="border-b border-border text-muted uppercase text-[11px]">
                    <tr>
                      <th className="py-2 pr-3">Channel</th>
                      <th className="py-2 pr-3">Destination</th>
                      <th className="py-2 pr-3">Event</th>
                      <th className="py-2 pr-3">Status</th>
                      <th className="py-2 pr-3">Attempts</th>
                      <th className="py-2 text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-border">
                    {deliveriesQuery.data!.content.map((d) => (
                      <tr key={d.id} className="hover:bg-elevated/40">
                        <td className="py-2 pr-3 font-mono">{d.channelType}</td>
                        <td className="py-2 pr-3 text-muted">{d.destinationMasked}</td>
                        <td className="py-2 pr-3">{d.eventType}</td>
                        <td className="py-2 pr-3">
                          <StatusBadge status={d.status} />
                        </td>
                        <td className="py-2 pr-3 tabular-nums">
                          {d.attemptCount}/{d.maxAttempts}
                        </td>
                        <td className="py-2 text-right space-x-1.5 whitespace-nowrap">
                          <button
                            type="button"
                            onClick={() => setSelectedDeliveryId(d.id)}
                            className="secondary"
                          >
                            Inspect
                          </button>
                          {(d.status === 'FAILED' || d.status === 'DEAD_LETTER') && (
                            <button
                              type="button"
                              onClick={() => retryDeliveryMut.mutate(d.id)}
                              className="secondary"
                            >
                              <RefreshCw className="h-3 w-3" aria-hidden="true" /> Retry
                            </button>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}

            {selectedDeliveryId && deliveryDetailQuery.data && (
              <div className="pt-3 border-t border-border space-y-2">
                <div className="flex justify-between items-center text-xs">
                  <span className="font-semibold">Delivery Details ({selectedDeliveryId})</span>
                  <button type="button" className="secondary" onClick={() => setSelectedDeliveryId(null)}>
                    Close
                  </button>
                </div>
                <JsonViewer data={deliveryDetailQuery.data} title="Sanitized Delivery Record" />
              </div>
            )}
          </Card>
        </div>
      )}

      <ConfirmDialog
        open={toggleTarget !== null}
        title={toggleTarget?.enabled ? 'Enable Integration?' : 'Disable Integration?'}
        description="Update alert delivery state for this external integration."
        confirmLabel="Confirm"
        variant="primary"
        pending={toggleIntMut.isPending}
        onConfirm={() => toggleTarget && toggleIntMut.mutate(toggleTarget)}
        onCancel={() => setToggleTarget(null)}
      />

      <ConfirmDialog
        open={deleteTargetId !== null}
        title="Remove Integration?"
        description="External webhooks and alerts will stop dispatching to this endpoint."
        confirmLabel="Remove Integration"
        pending={deleteIntMut.isPending}
        onConfirm={() => deleteTargetId && deleteIntMut.mutate(deleteTargetId)}
        onCancel={() => setDeleteTargetId(null)}
      />
    </div>
  );
}
