import { useEffect, useState } from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { setOnDegradedStatusHandler } from '@/lib/apiClient';
import { ErrorBoundary } from '@/components/ui/ErrorBoundary';
import {
  Activity,
  AlertOctagon,
  BarChart3,
  Bell,
  BookOpen,
  FileText,
  LogOut,
  Menu,
  Moon,
  Server,
  Settings,
  ShieldAlert,
  Sun,
  X,
} from 'lucide-react';
import { clsx } from 'clsx';
import { useAuth } from '@/context/AuthContext';
import { useProject } from '@/context/ProjectContext';
import { useTheme } from '@/context/ThemeContext';
import { notificationApi } from '@/lib/endpoints';
import { useProjectSse } from '@/hooks/useProjectSse';

const NAV_ITEMS = [
  { to: '/dashboard', label: 'Overview', icon: Activity },
  { to: '/incidents', label: 'Incidents', icon: AlertOctagon },
  { to: '/logs', label: 'Log Explorer', icon: FileText },
  { to: '/services', label: 'Services & Keys', icon: Server },
  { to: '/rules', label: 'Detection Rules', icon: ShieldAlert },
  { to: '/knowledge', label: 'Knowledge & RAG', icon: BookOpen },
  { to: '/analytics', label: 'Analytics & AI', icon: BarChart3 },
  { to: '/notifications', label: 'Notifications', icon: Bell },
  { to: '/settings', label: 'Project Settings', icon: Settings },
];

export function AppShell() {
  const { user, logout } = useAuth();
  const { projects, activeProject, activeProjectId, setActiveProjectId } = useProject();
  const { resolvedScheme, toggleQuick } = useTheme();
  const { sseStatus, recentEvents } = useProjectSse(activeProjectId);
  const [mobileOpen, setMobileOpen] = useState(false);
  const [isOnline, setIsOnline] = useState(() => (typeof navigator !== 'undefined' ? navigator.onLine : true));
  const [degradedBanner, setDegradedBanner] = useState<string | null>(null);
  const navigate = useNavigate();

  useEffect(() => {
    const onOnline = () => setIsOnline(true);
    const onOffline = () => setIsOnline(false);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    setOnDegradedStatusHandler((status, retryAfter) => {
      if (status === 429) {
        setDegradedBanner(`Rate limit reached${retryAfter ? ` — retry in ${retryAfter}s` : ''}.`);
      } else if (status === 503) {
        setDegradedBanner(`Backend capacity constrained (503)${retryAfter ? ` — retry in ${retryAfter}s` : ''}.`);
      } else {
        setDegradedBanner(null);
      }
    });
    return () => {
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
      setOnDegradedStatusHandler(null);
    };
  }, []);

  const unreadQuery = useQuery({
    queryKey: ['notifications', 'unread-count', activeProjectId],
    queryFn: () => notificationApi.unreadCount(activeProjectId ?? undefined),
    refetchInterval: () => (typeof document === 'undefined' || document.visibilityState === 'visible' ? 30_000 : false),
  });

  const unreadCount = unreadQuery.data?.unreadCount ?? 0;

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  return (
    <div className="min-h-screen flex bg-canvas text-fg">
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:fixed focus:top-2 focus:left-2 focus:z-50 focus:rounded focus:bg-accent focus:px-3 focus:py-2 focus:text-white"
      >
        Skip to main content
      </a>

      {/* Desktop Sidebar */}
      <aside className="hidden lg:flex lg:w-64 lg:flex-col border-r border-border bg-surface">
        <div className="h-14 flex items-center gap-2.5 px-4 border-b border-border">
          <div className="h-7 w-7 rounded-md bg-blue-600 flex items-center justify-center text-white font-bold text-sm">
            IQ
          </div>
          <div>
            <p className="text-sm font-bold tracking-tight">IncidentIQ</p>
            <p className="text-[11px] text-muted">AI Incident Control</p>
          </div>
        </div>

        <div className="p-3 border-b border-border">
          <label htmlFor="project-selector" className="block text-[11px] font-semibold uppercase tracking-wider text-muted mb-1">
            Active Project
          </label>
          <select
            id="project-selector"
            value={activeProjectId ?? ''}
            onChange={(e) => setActiveProjectId(e.target.value)}
            className="w-full rounded-md border border-border bg-canvas px-2.5 py-1.5 text-sm text-fg"
          >
            {projects.map((p) => (
              <option key={p.id} value={p.id}>
                {p.name} ({p.currentUserRole})
              </option>
            ))}
          </select>
        </div>

        <nav aria-label="Primary" className="flex-1 space-y-1 p-2.5 overflow-y-auto">
          {NAV_ITEMS.map(({ to, label, icon: Icon }) => (
            <NavLink
              key={to}
              to={to}
              className={({ isActive }) =>
                clsx(
                  'flex items-center justify-between rounded-md px-3 py-2 text-sm font-medium transition-colors',
                  isActive
                    ? 'bg-blue-500/15 text-blue-400 border border-blue-500/30'
                    : 'text-muted hover:bg-elevated hover:text-fg'
                )
              }
            >
              <span className="flex items-center gap-2.5">
                <Icon className="h-4 w-4" aria-hidden="true" />
                {label}
              </span>
              {to === '/notifications' && unreadCount > 0 && (
                <span className="rounded-full bg-red-500 px-1.5 py-0.5 text-[10px] font-bold text-white tabular-nums">
                  {unreadCount}
                </span>
              )}
            </NavLink>
          ))}
        </nav>

        <div className="border-t border-border p-3 space-y-2 text-xs">
          <div className="flex items-center justify-between text-muted">
            <span>Live SSE Stream</span>
            <span className="inline-flex items-center gap-1.5">
              <span
                className={clsx(
                  'h-2 w-2 rounded-full',
                  sseStatus === 'connected'
                    ? 'bg-emerald-400'
                    : sseStatus === 'reconnecting' || sseStatus === 'connecting'
                      ? 'bg-amber-400 animate-pulse'
                      : 'bg-slate-500'
                )}
              />
              <span className="capitalize">{sseStatus}</span>
            </span>
          </div>
          {activeProject && (
            <div className="flex items-center justify-between text-muted">
              <span>Role</span>
              <span className="font-mono text-fg">{activeProject.currentUserRole}</span>
            </div>
          )}
        </div>
      </aside>

      {/* Mobile Drawer */}
      {mobileOpen && (
        <div className="fixed inset-0 z-50 flex lg:hidden">
          <div className="fixed inset-0 bg-black/60" onClick={() => setMobileOpen(false)} />
          <div className="relative z-10 flex w-64 flex-col bg-surface border-r border-border">
            <div className="h-14 flex items-center justify-between px-4 border-b border-border">
              <span className="font-bold text-sm">IncidentIQ</span>
              <button type="button" onClick={() => setMobileOpen(false)} aria-label="Close navigation">
                <X className="h-5 w-5" />
              </button>
            </div>
            <nav aria-label="Mobile" className="flex-1 p-3 space-y-1">
              {NAV_ITEMS.map(({ to, label, icon: Icon }) => (
                <NavLink
                  key={to}
                  to={to}
                  onClick={() => setMobileOpen(false)}
                  className={({ isActive }) =>
                    clsx(
                      'flex items-center gap-2.5 rounded-md px-3 py-2 text-sm font-medium',
                      isActive ? 'bg-blue-500/15 text-blue-400' : 'text-muted hover:text-fg'
                    )
                  }
                >
                  <Icon className="h-4 w-4" aria-hidden="true" />
                  {label}
                </NavLink>
              ))}
            </nav>
          </div>
        </div>
      )}

      {/* Main Column */}
      <div className="flex-1 flex flex-col min-w-0">
        <header className="h-14 border-b border-border bg-surface px-4 flex items-center justify-between gap-4">
          <div className="flex items-center gap-3">
            <button
              type="button"
              className="lg:hidden rounded p-1.5 text-muted hover:bg-elevated hover:text-fg"
              onClick={() => setMobileOpen(true)}
              aria-label="Open navigation menu"
            >
              <Menu className="h-5 w-5" />
            </button>
            <div className="hidden sm:block text-xs text-muted" aria-live="polite">
              {recentEvents[0] ? (
                <span className="inline-flex items-center gap-2 rounded-full bg-elevated px-2.5 py-1 border border-border">
                  <span className="h-1.5 w-1.5 rounded-full bg-emerald-400" />
                  <span className="font-mono text-[11px] text-fg">{recentEvents[0].eventType}</span>
                  <span className="truncate max-w-xs">{recentEvents[0].title}</span>
                </span>
              ) : (
                <span>Operational Command Center</span>
              )}
            </div>
          </div>

          <div className="flex items-center gap-2">
            <Link
              to="/notifications"
              className="relative rounded-md border border-border bg-elevated p-2 text-muted hover:text-fg"
              aria-label={`Notifications inbox (${unreadCount} unread)`}
            >
              <Bell className="h-4 w-4" aria-hidden="true" />
              {unreadCount > 0 && (
                <span className="absolute -top-1 -right-1 rounded-full bg-red-500 px-1 text-[10px] font-bold text-white tabular-nums">
                  {unreadCount}
                </span>
              )}
            </Link>

            <button
              type="button"
              onClick={toggleQuick}
              className="rounded-md border border-border bg-elevated p-2 text-muted hover:text-fg"
              aria-label={resolvedScheme === 'dark' ? 'Switch to light theme' : 'Switch to dark theme'}
            >
              {resolvedScheme === 'dark' ? <Sun className="h-4 w-4" /> : <Moon className="h-4 w-4" />}
            </button>

            <div className="hidden sm:flex items-center gap-2 pl-2 border-l border-border">
              <div className="text-right">
                <p className="text-xs font-medium leading-tight">
                  {user?.firstName} {user?.lastName}
                </p>
                <p className="text-[11px] text-muted leading-tight">{user?.email}</p>
              </div>
              <button
                type="button"
                onClick={() => void handleLogout()}
                className="rounded-md border border-border bg-elevated p-2 text-muted hover:text-red-400"
                aria-label="Sign out"
              >
                <LogOut className="h-4 w-4" />
              </button>
            </div>
          </div>
        </header>

        {(!isOnline || degradedBanner) && (
          <div
            role="status"
            className="border-b border-amber-500/40 bg-amber-500/10 px-4 py-2 text-xs text-amber-200 flex items-center justify-between"
          >
            <span>
              {!isOnline
                ? 'Network offline — live updates and mutations are paused until connection returns.'
                : degradedBanner}
            </span>
            {degradedBanner && (
              <button
                type="button"
                onClick={() => setDegradedBanner(null)}
                className="underline hover:no-underline ml-3"
              >
                Dismiss
              </button>
            )}
          </div>
        )}

        <main id="main-content" className="flex-1 p-4 sm:p-6 overflow-x-hidden">
          <ErrorBoundary>
            <Outlet />
          </ErrorBoundary>
        </main>
      </div>
    </div>
  );
}
