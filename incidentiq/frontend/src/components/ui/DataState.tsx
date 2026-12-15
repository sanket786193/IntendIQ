import React from 'react';
import { AlertTriangle, Inbox, RefreshCw } from 'lucide-react';

export function PageHeader({
  title,
  subtitle,
  actions,
  meta,
}: {
  title: React.ReactNode;
  subtitle?: React.ReactNode;
  actions?: React.ReactNode;
  meta?: React.ReactNode;
}) {
  return (
    <div className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-3 pb-4 border-b border-border">
      <div className="space-y-1 min-w-0">
        {meta && <div className="flex flex-wrap items-center gap-2 text-xs text-muted">{meta}</div>}
        <h1 className="text-2xl sm:text-[26px] font-bold tracking-tight text-fg leading-tight">{title}</h1>
        {subtitle && <p className="text-xs sm:text-[13px] text-muted leading-relaxed">{subtitle}</p>}
      </div>
      {actions && <div className="flex flex-wrap items-center gap-2 shrink-0">{actions}</div>}
    </div>
  );
}

export function PaginationBar({
  page,
  totalPages,
  totalElements,
  hasNext,
  onPageChange,
}: {
  page: number;
  totalPages?: number;
  totalElements?: number;
  hasNext?: boolean;
  onPageChange: (nextPage: number) => void;
}) {
  const canNext = hasNext !== undefined ? hasNext : totalPages !== undefined ? page + 1 < totalPages : false;
  return (
    <div className="flex flex-wrap items-center justify-between gap-2 text-xs text-muted pt-1">
      <span className="tabular-nums">
        Page {page + 1}
        {totalPages !== undefined && totalPages > 0 ? ` of ${totalPages}` : ''}
        {totalElements !== undefined ? ` • ${totalElements.toLocaleString()} total` : ''}
      </span>
      <div className="flex items-center gap-1.5">
        <button
          type="button"
          className="secondary"
          disabled={page <= 0}
          onClick={() => onPageChange(Math.max(0, page - 1))}
        >
          Previous
        </button>
        <button type="button" className="secondary" disabled={!canNext} onClick={() => onPageChange(page + 1)}>
          Next
        </button>
      </div>
    </div>
  );
}

export function LoadingPanel({ label = 'Loading telemetry...' }: { label?: string }) {
  return (
    <div
      role="status"
      aria-live="polite"
      className="flex flex-col items-center justify-center rounded-lg border border-border bg-surface p-10 text-xs text-muted gap-3"
    >
      <div className="h-5 w-5 animate-spin rounded-full border-2 border-fg border-t-transparent" />
      <span>{label}</span>
    </div>
  );
}

export function SkeletonRows({ rows = 4 }: { rows?: number }) {
  return (
    <div className="space-y-2 p-4" aria-hidden="true">
      {Array.from({ length: rows }).map((_, i) => (
        <div key={i} className="h-9 w-full rounded bg-elevated animate-pulse" />
      ))}
    </div>
  );
}

export function EmptyPanel({
  title,
  description,
  action,
}: {
  title: string;
  description: string;
  action?: React.ReactNode;
}) {
  return (
    <div className="flex flex-col items-center justify-center rounded-lg border border-dashed border-border bg-surface p-10 text-center">
      <Inbox className="h-7 w-7 text-muted mb-2.5" aria-hidden="true" />
      <p className="text-sm font-semibold text-fg">{title}</p>
      <p className="mt-1 max-w-md text-xs text-muted leading-relaxed">{description}</p>
      {action && <div className="mt-4">{action}</div>}
    </div>
  );
}

export function ErrorPanel({
  title = 'Request failed',
  message,
  onRetry,
}: {
  title?: string;
  message: string;
  onRetry?: () => void;
}) {
  return (
    <div
      role="alert"
      className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 rounded-lg border border-red-500/40 bg-red-500/10 p-4 text-xs"
    >
      <div className="flex items-start gap-2.5">
        <AlertTriangle className="h-4 w-4 text-red-400 shrink-0 mt-0.5" aria-hidden="true" />
        <div>
          <p className="font-semibold text-red-400">{title}</p>
          <p className="text-fg/90 mt-0.5">{message}</p>
        </div>
      </div>
      {onRetry && (
        <button
          type="button"
          onClick={onRetry}
          className="secondary border-red-500/40 text-red-400 hover:bg-red-500/15 shrink-0"
        >
          <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" /> Retry
        </button>
      )}
    </div>
  );
}
