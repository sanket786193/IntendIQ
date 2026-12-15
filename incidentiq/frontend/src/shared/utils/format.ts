export function formatDurationSeconds(seconds?: number | null): string {
  if (seconds === undefined || seconds === null || Number.isNaN(seconds)) return '—';
  if (seconds < 60) return `${Math.round(seconds)}s`;
  if (seconds < 3600) return `${Math.round(seconds / 60)}m`;
  return `${(seconds / 3600).toFixed(1)}h`;
}

export function getStoredTimezone(): string | undefined {
  try {
    const val = localStorage.getItem('zone');
    return val && val.trim() ? val : undefined;
  } catch {
    return undefined;
  }
}

export function setStoredTimezone(zone: string) {
  try {
    if (zone) {
      localStorage.setItem('zone', zone);
    } else {
      localStorage.removeItem('zone');
    }
  } catch {
    // Ignore storage restriction
  }
}

export function formatDateTime(iso?: string | null): string {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  const timeZone = getStoredTimezone();
  return d.toLocaleString(undefined, timeZone ? { timeZone } : undefined);
}

export function formatRelativeTime(iso?: string | null): string {
  if (!iso) return '—';
  const diffMs = Date.now() - new Date(iso).getTime();
  if (Number.isNaN(diffMs)) return '—';
  const sec = Math.floor(diffMs / 1000);
  if (sec < 60) return `${Math.max(sec, 0)}s ago`;
  const min = Math.floor(sec / 60);
  if (min < 60) return `${min}m ago`;
  const hr = Math.floor(min / 60);
  if (hr < 24) return `${hr}h ago`;
  return `${Math.floor(hr / 24)}d ago`;
}

export function formatTimeShort(iso?: string | null): string {
  if (!iso) return '—';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  const timeZone = getStoredTimezone();
  return d.toLocaleTimeString(undefined, {
    hour: '2-digit',
    minute: '2-digit',
    ...(timeZone ? { timeZone } : {}),
  });
}

export function getSafeProjectRole(role?: string | null): 'OWNER' | 'MAINTAINER' | 'RESPONDER' | 'VIEWER' {
  if (role === 'OWNER' || role === 'MAINTAINER' || role === 'RESPONDER' || role === 'VIEWER') {
    return role;
  }
  return 'VIEWER';
}
