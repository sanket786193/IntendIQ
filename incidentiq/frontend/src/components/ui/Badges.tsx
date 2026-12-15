import React from 'react';
import { clsx } from 'clsx';
import { AlertCircle, AlertTriangle, Info, OctagonAlert } from 'lucide-react';
export { formatDateTime, formatDurationSeconds, formatRelativeTime } from '@/shared/utils/format';

export function SeverityBadge({ severity }: { severity: string }) {
  const s = (severity || 'MEDIUM').toUpperCase();
  const styles: Record<string, string> = {
    CRITICAL: 'bg-red-500/15 text-red-400 border-red-500/40',
    HIGH: 'bg-orange-500/15 text-orange-400 border-orange-500/40',
    MEDIUM: 'bg-amber-500/15 text-amber-400 border-amber-500/40',
    LOW: 'bg-elevated text-muted border-border',
  };
  const Icon =
    s === 'CRITICAL'
      ? OctagonAlert
      : s === 'HIGH'
        ? AlertTriangle
        : s === 'MEDIUM'
          ? AlertCircle
          : Info;

  return (
    <span
      className={clsx(
        'inline-flex items-center gap-1 px-2 py-0.5 rounded border text-[11px] font-semibold uppercase tracking-wide whitespace-nowrap',
        styles[s] ?? 'bg-elevated text-muted border-border',
      )}
    >
      <Icon className="h-3 w-3 shrink-0" aria-hidden="true" />
      <span>{s}</span>
    </span>
  );
}

export function StatusBadge({ status }: { status: string }) {
  const s = (status || '').toUpperCase();
  let style = 'bg-elevated text-fg border-border';
  let dot = 'bg-muted';

  if (['OPEN', 'FAILED', 'DEAD_LETTER', 'REJECTED', 'REVOKED', 'EXPIRED', 'DELETED'].includes(s)) {
    style = 'bg-red-500/10 text-red-400 border-red-500/35';
    dot = 'bg-red-400';
  } else if (
    ['ACKNOWLEDGED', 'INVESTIGATING', 'INDEXING', 'PENDING', 'PROCESSING', 'RETRY_SCHEDULED', 'REOPENED', 'QUEUED', 'RUNNING'].includes(s)
  ) {
    style = 'bg-amber-500/10 text-amber-400 border-amber-500/35';
    dot = 'bg-amber-400';
  } else if (['MITIGATED', 'STALE', 'SUPPRESSED', 'DISABLED', 'INSUFFICIENT_EVIDENCE'].includes(s)) {
    style = 'bg-elevated text-fg border-border-strong';
    dot = 'bg-muted';
  } else if (
    ['RESOLVED', 'INDEXED', 'VERIFIED', 'SENT', 'ACTIVE', 'COMPLETED', 'RECOVERED', 'HYPOTHESES_AVAILABLE', 'READ'].includes(s)
  ) {
    style = 'bg-emerald-500/10 text-emerald-400 border-emerald-500/35';
    dot = 'bg-emerald-400';
  } else if (['MERGED', 'ARCHIVED', 'UNREAD'].includes(s)) {
    style = 'bg-elevated text-fg border-border';
    dot = 'bg-fg';
  }

  return (
    <span
      className={clsx(
        'inline-flex items-center gap-1.5 px-2 py-0.5 rounded border text-[11px] font-medium whitespace-nowrap',
        style,
      )}
    >
      <span className={clsx('h-1.5 w-1.5 rounded-full shrink-0', dot)} aria-hidden="true" />
      <span>{s}</span>
    </span>
  );
}

export function LogLevelBadge({ level }: { level: string }) {
  const l = (level || 'INFO').toUpperCase();
  const styles: Record<string, string> = {
    FATAL: 'bg-red-500/15 text-red-400 border-red-500/40',
    ERROR: 'bg-red-500/10 text-red-400 border-red-500/35',
    WARN: 'bg-amber-500/10 text-amber-400 border-amber-500/35',
    INFO: 'bg-elevated text-fg border-border',
    DEBUG: 'bg-elevated text-muted border-border',
    TRACE: 'bg-canvas text-muted border-border',
  };
  return (
    <span
      className={clsx(
        'inline-flex items-center px-1.5 py-0.5 rounded border font-mono text-[11px] font-semibold whitespace-nowrap',
        styles[l] ?? 'bg-elevated text-muted border-border',
      )}
    >
      {l}
    </span>
  );
}

export function RoleBadge({ role }: { role: string }) {
  const r = (role || 'VIEWER').toUpperCase();
  const styles: Record<string, string> = {
    OWNER: 'bg-elevated text-fg border-border-strong',
    MAINTAINER: 'bg-elevated text-fg border-border',
    RESPONDER: 'bg-canvas text-fg border-border',
    VIEWER: 'bg-canvas text-muted border-border',
  };
  return (
    <span
      className={clsx(
        'inline-flex items-center px-2 py-0.5 rounded border font-mono text-[11px] font-semibold',
        styles[r] ?? styles.VIEWER,
      )}
    >
      {r}
    </span>
  );
}

export function Card({
  children,
  className,
}: {
  children: React.ReactNode;
  className?: string;
}) {
  return (
    <div className={clsx('rounded-lg border border-border bg-surface p-4', className)}>
      {children}
    </div>
  );
}

export function MetricCard({
  label,
  value,
  hint,
  icon,
  tone = 'default',
}: {
  label: string;
  value: React.ReactNode;
  hint?: React.ReactNode;
  icon?: React.ReactNode;
  tone?: 'default' | 'critical' | 'success' | 'accent';
}) {
  return (
    <Card className="p-4">
      <div className="flex items-center justify-between gap-2 text-xs text-muted mb-1.5">
        <span className="truncate font-medium">{label}</span>
        {icon}
      </div>
      <p
        className={clsx(
          'text-[28px] leading-tight font-semibold tabular-nums tracking-tight',
          tone === 'critical' && 'text-red-400',
          tone === 'success' && 'text-emerald-400',
          (tone === 'default' || tone === 'accent') && 'text-fg',
        )}
      >
        {value}
      </p>
      {hint && <div className="text-[12px] text-muted mt-1.5 tabular-nums">{hint}</div>}
    </Card>
  );
}
