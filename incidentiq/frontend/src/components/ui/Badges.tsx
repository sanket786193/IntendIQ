import React from 'react';
import { clsx } from 'clsx';

export function SeverityBadge({ severity }: { severity: string }) {
  const s = (severity || 'MEDIUM').toUpperCase();
  const styles: Record<string, string> = {
    CRITICAL: 'bg-red-500/15 text-red-400 border-red-500/40',
    HIGH: 'bg-orange-500/15 text-orange-400 border-orange-500/40',
    MEDIUM: 'bg-amber-500/15 text-amber-400 border-amber-500/40',
    LOW: 'bg-blue-500/15 text-blue-400 border-blue-500/40',
  };
  return (
    <span
      className={clsx(
        'inline-flex items-center px-2 py-0.5 rounded border text-xs font-semibold uppercase tracking-wide',
        styles[s] ?? 'bg-slate-500/15 text-slate-400 border-slate-500/30'
      )}
    >
      {s}
    </span>
  );
}

export function StatusBadge({ status }: { status: string }) {
  const s = (status || '').toUpperCase();
  let style = 'bg-slate-500/15 text-slate-300 border-slate-500/30';
  if (['OPEN', 'FAILED', 'DEAD_LETTER', 'REJECTED'].includes(s)) {
    style = 'bg-red-500/15 text-red-400 border-red-500/35';
  } else if (['ACKNOWLEDGED', 'INVESTIGATING', 'INDEXING', 'PENDING', 'PROCESSING', 'RETRY_SCHEDULED'].includes(s)) {
    style = 'bg-amber-500/15 text-amber-400 border-amber-500/35';
  } else if (['MITIGATED', 'STALE'].includes(s)) {
    style = 'bg-cyan-500/15 text-cyan-400 border-cyan-500/35';
  } else if (['RESOLVED', 'INDEXED', 'VERIFIED', 'SENT', 'ACTIVE', 'COMPLETED'].includes(s)) {
    style = 'bg-emerald-500/15 text-emerald-400 border-emerald-500/35';
  }
  return (
    <span className={clsx('inline-flex items-center px-2 py-0.5 rounded border text-xs font-medium', style)}>
      {s}
    </span>
  );
}

export function LogLevelBadge({ level }: { level: string }) {
  const l = (level || 'INFO').toUpperCase();
  const styles: Record<string, string> = {
    FATAL: 'bg-red-600/20 text-red-400 border-red-500/40',
    ERROR: 'bg-rose-500/15 text-rose-400 border-rose-500/35',
    WARN: 'bg-amber-500/15 text-amber-400 border-amber-500/35',
    INFO: 'bg-sky-500/15 text-sky-400 border-sky-500/35',
    DEBUG: 'bg-slate-500/15 text-slate-400 border-slate-500/30',
    TRACE: 'bg-slate-500/10 text-slate-500 border-slate-500/20',
  };
  return (
    <span className={clsx('inline-flex items-center px-1.5 py-0.5 rounded border font-mono text-[11px] font-semibold', styles[l] ?? '')}>
      {l}
    </span>
  );
}

export function formatDurationSeconds(seconds?: number | null): string {
  if (seconds === undefined || seconds === null || Number.isNaN(seconds)) return '—';
  if (seconds < 60) return `${Math.round(seconds)}s`;
  if (seconds < 3600) return `${Math.round(seconds / 60)}m`;
  return `${(seconds / 3600).toFixed(1)}h`;
}

export function formatDateTime(iso?: string | null): string {
  if (!iso) return '—';
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? iso : d.toLocaleString();
}

export function Card({
  children,
  className,
}: {
  children: React.ReactNode;
  className?: string;
}) {
  return (
    <div className={clsx('rounded-lg border border-border bg-surface p-4 shadow-sm', className)}>
      {children}
    </div>
  );
}
