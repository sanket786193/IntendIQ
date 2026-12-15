import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { detectionApi, serviceApi } from '@/lib/endpoints';
import { ApiError } from '@/lib/apiClient';
import type { DetectionRule, OpenApiSchemas } from '@/types/api';
import { ConfirmDialog } from '@/shared/components/ConfirmDialog';

const LEVELS = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'] as const;

const RULE_EXPLANATIONS: Record<string, string> = {
  ERROR_COUNT: 'Triggers when matching ERROR/FATAL log events reach the configured count inside the sliding window.',
  ERROR_RATE: 'Triggers when the failure percentage over all service logs in the window exceeds the threshold (requires minimum samples).',
  LATENCY_THRESHOLD: 'Triggers when latency-attributed events exceed the latency millisecond threshold for the configured violations count.',
  CRITICAL_EVENT: 'Triggers immediately on FATAL logs matching configured critical exception patterns.',
};

export function RuleEditor({ project, rule: r }: { project: string; rule?: DetectionRule }) {
  const queryClient = useQueryClient();
  const [type, setType] = useState(r?.ruleType || 'ERROR_COUNT');
  const [error, setError] = useState<string | null>(null);
  const [savedMsg, setSavedMsg] = useState<string | null>(null);
  const [confirmOp, setConfirmOp] = useState<'enable' | 'disable' | 'archive' | 'suppress' | null>(null);

  const servicesQuery = useQuery({
    queryKey: ['services', project],
    queryFn: () => serviceApi.list(project),
  });

  const t = r?.thresholdConfig;

  const saveMut = useMutation({
    mutationFn: (payload: OpenApiSchemas['CreateDetectionRuleRequest']) => {
      if (r) {
        const { type: _ignored, ...patch } = payload;
        return detectionApi.updateRule(project, r.id, patch);
      }
      return detectionApi.createRule(project, payload);
    },
    onSuccess: () => {
      setError(null);
      setSavedMsg('Saved');
      void queryClient.invalidateQueries({ queryKey: ['rules', project] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Failed to save rule'),
  });

  const lifecycleMut = useMutation({
    mutationFn: async (op: 'enable' | 'disable' | 'archive' | 'suppress') => {
      if (!r) throw new Error('Rule missing');
      switch (op) {
        case 'enable':
          return detectionApi.enableRule(project, r.id);
        case 'disable':
          return detectionApi.disableRule(project, r.id);
        case 'archive':
          return detectionApi.archiveRule(project, r.id);
        case 'suppress':
          return detectionApi.suppressRule(
            project,
            r.id,
            new Date(Date.now() + 3600_000).toISOString(),
          );
      }
    },
    onSuccess: () => {
      setConfirmOp(null);
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['rules', project] });
    },
    onError: (err) => {
      setConfirmOp(null);
      setError(err instanceof ApiError ? err.message : 'Rule update failed');
    },
  });

  function numberField(name: string, label: string, value: number, min = 1, max?: number) {
    return (
      <label className="block space-y-1 text-xs text-muted">
        <span>{label}</span>
        <input
          className="field text-xs"
          type="number"
          required
          min={min}
          max={max}
          step={name === 'thresholdPercent' ? 'any' : 1}
          name={name}
          defaultValue={value}
        />
      </label>
    );
  }

  return (
    <div className="space-y-2.5 text-xs">
      <details>
        <summary className="text-xs font-semibold text-fg">
          {r ? 'Edit conditions' : 'Create detection rule'}
        </summary>

        <p className="mt-2 rounded border border-border bg-canvas px-3 py-2 text-[11px] text-muted">
          {RULE_EXPLANATIONS[type] || 'Configure sliding-window threshold conditions for automated detection.'}
        </p>

        <form
          className="grid grid-cols-1 sm:grid-cols-2 gap-3 py-3"
          onSubmit={(e) => {
            e.preventDefault();
            const f = new FormData(e.currentTarget);
            const str = (k: string) => String(f.get(k) ?? '').trim();
            const num = (k: string) => (f.has(k) && str(k) !== '' ? Number(str(k)) : undefined);
            const payload: OpenApiSchemas['CreateDetectionRuleRequest'] = {
              name: str('name'),
              description: str('description') || undefined,
              type,
              severity: str('severity') as OpenApiSchemas['CreateDetectionRuleRequest']['severity'],
              serviceId: str('serviceId') || undefined,
              environment: str('environment') || undefined,
              groupBy: (str('groupBy') || 'SERVICE') as OpenApiSchemas['CreateDetectionRuleRequest']['groupBy'],
              windowSeconds: num('windowSeconds'),
              minimumSamples: num('minimumSamples'),
              cooldownSeconds: num('cooldownSeconds'),
              threshold: num('threshold'),
              thresholdPercent: num('thresholdPercent'),
              latencyThresholdMs: num('latencyThresholdMs'),
              minimumViolations: num('minimumViolations'),
              escalationMultiplier: t?.escalationMultiplier,
              conditions: r
                ? undefined
                : type === 'CRITICAL_EVENT'
                  ? { levels: ['FATAL'] }
                  : type === 'ERROR_COUNT'
                    ? { levels: ['ERROR', 'FATAL'] }
                    : undefined,
              recovery: str('duration')
                ? {
                    recoveryThreshold: Number(str('recovery') || 0),
                    recoveryDurationSeconds: num('duration'),
                    minimumRecoverySamples: 1,
                  }
                : undefined,
            };
            saveMut.mutate(payload);
          }}
        >
          <label className="block space-y-1 text-muted">
            <span>Name</span>
            <input className="field text-xs" name="name" required maxLength={150} defaultValue={r?.name} />
          </label>

          <label className="block space-y-1 text-muted">
            <span>Description</span>
            <input className="field text-xs" name="description" defaultValue={r?.description} />
          </label>

          <label className="block space-y-1 text-muted">
            <span>Signal</span>
            <select
              className="field text-xs"
              value={type}
              disabled={Boolean(r)}
              onChange={(e) => setType(e.target.value)}
            >
              {['ERROR_COUNT', 'ERROR_RATE', 'LATENCY_THRESHOLD', 'CRITICAL_EVENT'].map((v) => (
                <option key={v} value={v}>
                  {v}
                </option>
              ))}
            </select>
          </label>

          <label className="block space-y-1 text-muted">
            <span>Target service</span>
            <select className="field text-xs" name="serviceId" defaultValue={r?.serviceId || ''}>
              <option value="">Project-wide</option>
              {servicesQuery.data?.content.map((s) => (
                <option value={s.id} key={s.id}>
                  {s.name}
                </option>
              ))}
            </select>
          </label>

          <label className="block space-y-1 text-muted">
            <span>Environment</span>
            <select className="field text-xs" name="environment" defaultValue={r?.environment || ''}>
              <option value="">All</option>
              {['DEVELOPMENT', 'STAGING', 'PRODUCTION'].map((v) => (
                <option key={v} value={v}>
                  {v}
                </option>
              ))}
            </select>
          </label>

          <label className="block space-y-1 text-muted">
            <span>Group by</span>
            <select className="field text-xs" name="groupBy" defaultValue={r?.groupingStrategy || 'SERVICE'}>
              {['SERVICE', 'ERROR_FINGERPRINT', 'TRACE_ID'].map((v) => (
                <option key={v} value={v}>
                  {v}
                </option>
              ))}
            </select>
          </label>

          {type === 'ERROR_COUNT' && numberField('threshold', 'Matching errors', t?.countThreshold ?? 5)}
          {type === 'ERROR_RATE' &&
            numberField('thresholdPercent', 'Error threshold (%)', t?.percentageThreshold ?? 10, 0.01, 100)}
          {type === 'LATENCY_THRESHOLD' && (
            <>
              {numberField('latencyThresholdMs', 'Latency (ms)', t?.latencyThresholdMs ?? 1000)}
              {numberField('minimumViolations', 'Minimum violations', t?.minimumViolations ?? 3)}
            </>
          )}
          {type === 'CRITICAL_EVENT' && (
            <p className="sm:col-span-2 text-xs text-muted">New critical event rules match FATAL logs.</p>
          )}

          {numberField('windowSeconds', 'Window (seconds)', r?.windowSeconds ?? 60)}
          {numberField('minimumSamples', 'Minimum samples', r?.minimumSamples ?? 1)}
          {numberField('cooldownSeconds', 'Cooldown (seconds)', r?.cooldownSeconds ?? 300, 0)}

          <label className="block space-y-1 text-muted">
            <span>Severity</span>
            <select className="field text-xs" name="severity" defaultValue={r?.severity || 'HIGH'}>
              {LEVELS.map((v) => (
                <option key={v} value={v}>
                  {v}
                </option>
              ))}
            </select>
          </label>

          <label className="block space-y-1 text-muted">
            <span>Recovery duration (s, optional)</span>
            <input className="field text-xs" type="number" min="1" name="duration" />
          </label>
          {numberField('recovery', 'Recovery threshold if duration set', 0, 0)}

          <div className="sm:col-span-2 flex items-center gap-2 pt-1">
            <button type="submit" disabled={saveMut.isPending} className="primary">
              {r ? 'Save changes' : 'Create rule'}
            </button>
          </div>
        </form>
      </details>

      {r && (
        <div className="toolbar">
          <button
            type="button"
            disabled={lifecycleMut.isPending}
            className="secondary capitalize"
            onClick={() => setConfirmOp(r.status === 'ACTIVE' ? 'disable' : 'enable')}
          >
            {r.status === 'ACTIVE' ? 'disable' : 'enable'}
          </button>
          {r.status === 'ACTIVE' && (
            <button
              type="button"
              disabled={lifecycleMut.isPending}
              className="secondary"
              onClick={() => setConfirmOp('suppress')}
            >
              Suppress 1h
            </button>
          )}
          <button
            type="button"
            disabled={lifecycleMut.isPending}
            className="danger capitalize"
            onClick={() => setConfirmOp('archive')}
          >
            archive
          </button>
        </div>
      )}

      {error && <p role="alert" className="text-red-400">{error}</p>}
      {savedMsg && !error && <p role="status" className="text-emerald-400">{savedMsg}</p>}

      <ConfirmDialog
        open={confirmOp !== null}
        title={`${confirmOp === 'archive' ? 'Archive' : confirmOp === 'suppress' ? 'Suppress 1h' : confirmOp === 'disable' ? 'Disable' : 'Enable'} rule "${r?.name}"?`}
        description={
          confirmOp === 'archive'
            ? 'Archiving permanently retires this detection rule.'
            : confirmOp === 'suppress'
              ? 'Suppressing mutes incident opening for 1 hour.'
              : 'Update rule evaluation status.'
        }
        confirmLabel="Confirm"
        variant={confirmOp === 'archive' ? 'danger' : 'primary'}
        pending={lifecycleMut.isPending}
        onConfirm={() => confirmOp && lifecycleMut.mutate(confirmOp)}
        onCancel={() => setConfirmOp(null)}
      />
    </div>
  );
}
