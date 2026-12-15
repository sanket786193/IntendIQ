import { useEffect, useState } from 'react';
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import {
  Activity,
  AlertOctagon,
  BarChart3,
  Bell,
  BookOpen,
  BrainCircuit,
  FileText,
  LogOut,
  Menu,
  Moon,
  PanelLeft,
  PanelsTopLeft,
  Plug,
  Search,
  Server,
  Settings,
  ShieldAlert,
  Sun,
  User,
  X,
} from 'lucide-react';
import { clsx } from 'clsx';
import { useAuth } from '@/context/AuthContext';
import { useProject } from '@/context/ProjectContext';
import { useTheme } from '@/context/ThemeContext';
import { notificationApi } from '@/lib/endpoints';
import { setOnDegradedStatusHandler } from '@/lib/apiClient';
import { useProjectSse } from '@/hooks/useProjectSse';
import { ErrorBoundary } from '@/components/ui/ErrorBoundary';
import { RoleBadge } from '@/components/ui/Badges';
import { InboxPreview } from '@/features/InboxPreview';
import { buildProjectPath } from '@/shared/hooks/useProjectPath';
import { BrandMark } from '@/shared/components/BrandMark';
import { CommandPalette } from '@/shared/components/CommandPalette';
import { useDocumentMeta } from '@/shared/hooks/useDocumentMeta';

interface NavEntry {
  section: string;
  label: string;
  icon: typeof Activity;
  group: 'monitor' | 'ops' | 'account';
  global?: boolean;
  requiresManage?: boolean;
}

const NAV_ENTRIES: NavEntry[] = [
  { section: 'overview', label: 'Overview', icon: Activity, group: 'monitor' },
  { section: 'incidents', label: 'Incidents', icon: AlertOctagon, group: 'monitor' },
  { section: 'logs', label: 'Log Explorer', icon: FileText, group: 'monitor' },
  { section: 'services', label: 'Services & Keys', icon: Server, group: 'monitor' },
  { section: 'detection-rules', label: 'Detection Rules', icon: ShieldAlert, group: 'monitor' },
  { section: 'analyses', label: 'AI Investigations', icon: BrainCircuit, group: 'monitor' },
  { section: 'knowledge', label: 'Knowledge Base', icon: BookOpen, group: 'monitor' },
  { section: 'analytics', label: 'Analytics', icon: BarChart3, group: 'monitor' },
  { section: '/notifications', label: 'Notifications', icon: Bell, group: 'ops', global: true },
  { section: 'integrations', label: 'Integrations', icon: Plug, group: 'ops', requiresManage: true },
  { section: 'settings', label: 'Project Settings', icon: Settings, group: 'ops' },
  { section: '/projects', label: 'Projects', icon: PanelsTopLeft, group: 'account', global: true },
  { section: '/settings/profile', label: 'My Profile', icon: User, group: 'account', global: true },
];

export function AppShell() {
  useDocumentMeta({
    title: 'IncidentIQ — Operational Console',
    description: 'Authenticated production incident response console.',
    robots: 'noindex,nofollow',
  });
  const { user, logout } = useAuth();
  const { isLoading, projects, activeProject, activeProjectId, setActiveProjectId } = useProject();
  const { resolvedScheme, toggleQuick } = useTheme();
  const { sseStatus, recentEvents } = useProjectSse(activeProjectId);
  const [mobileOpen, setMobileOpen] = useState(false);
  const [commandOpen, setCommandOpen] = useState(false);
  const [isOnline, setIsOnline] = useState(() =>
    typeof navigator !== 'undefined' ? navigator.onLine : true,
  );
  const [degradedBanner, setDegradedBanner] = useState<string | null>(null);
  const navigate = useNavigate();
  const { pathname } = useLocation();
  const [collapsed, setCollapsed] = useState(() => localStorage.getItem('compact-nav') === 'yes');

  const canManage = ['OWNER', 'MAINTAINER'].includes(activeProject?.currentUserRole || '');

  const visibleNav = NAV_ENTRIES.filter((item) => {
    if (item.requiresManage && !canManage) return false;
    if (!item.global && !activeProjectId) return false;
    return true;
  });

  const resolveNavTarget = (entry: NavEntry) =>
    entry.global ? entry.section : buildProjectPath(activeProjectId, entry.section);

  const switchTo = (nextProjectId: string) => {
    setActiveProjectId(nextProjectId);
    const match = pathname.match(/^\/projects\/[^/]+\/([^/]+)/);
    const section = match ? match[1] : 'overview';
    navigate(`/projects/${nextProjectId}/${section}`);
    setMobileOpen(false);
  };

  useEffect(() => {
    const onOnline = () => setIsOnline(true);
    const onOffline = () => setIsOnline(false);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    setOnDegradedStatusHandler((status, retryAfter) => {
      if (status === 429) {
        setDegradedBanner(`Rate limit reached${retryAfter ? ` — retry in ${retryAfter}s` : ''}.`);
      } else if (status === 503) {
        setDegradedBanner(
          `Backend capacity constrained (503)${retryAfter ? ` — retry in ${retryAfter}s` : ''}.`,
        );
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

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        setCommandOpen((v) => !v);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, []);

  const unreadQuery = useQuery({
    queryKey: ['notifications', 'unread-count', activeProjectId],
    queryFn: () => notificationApi.unreadCount(activeProjectId ?? undefined),
    refetchInterval: () =>
      typeof document === 'undefined' || document.visibilityState === 'visible' ? 30_000 : false,
  });

  const unreadCount = unreadQuery.data?.unreadCount ?? 0;

  const activeNavEntry = visibleNav.find((n) => {
    const target = resolveNavTarget(n);
    return pathname === target || pathname.startsWith(target + '/');
  });

  const handleLogout = async () => {
    await logout();
    navigate('/login');
  };

  const renderNavLinks = (onSelect?: () => void) => (
    <div className="space-y-4">
      {(['monitor', 'ops', 'account'] as const).map((group) => {
        const items = visibleNav.filter((i) => i.group === group);
        if (items.length === 0) return null;
        return (
          <div key={group} className="space-y-0.5">
            <p className="px-3 pb-1 text-[10px] font-semibold uppercase tracking-wider text-muted/80">
              {group === 'monitor' ? 'Telemetry & Triage' : group === 'ops' ? 'Operations' : 'Workspace'}
            </p>
            {items.map((entry) => {
              const to = resolveNavTarget(entry);
              const Icon = entry.icon;
              return (
                <NavLink
                  key={entry.section}
                  to={to}
                  end={entry.section === '/projects'}
                  onClick={onSelect}
                  className={({ isActive }) =>
                    clsx(
                      'flex items-center justify-between rounded-md px-3 py-1.5 text-xs font-medium transition-colors duration-150',
                      isActive
                        ? 'bg-accent text-fg font-semibold border border-border'
                        : 'text-muted hover:bg-elevated hover:text-fg border border-transparent',
                    )
                  }
                >
                  <span className="flex items-center gap-2.5 min-w-0">
                    <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
                    <span className="truncate">{entry.label}</span>
                  </span>
                  {entry.section === '/notifications' && unreadCount > 0 && (
                    <span className="rounded-full bg-red-500 px-1.5 py-0.2 text-[10px] font-bold text-white tabular-nums">
                      {unreadCount}
                    </span>
                  )}
                </NavLink>
              );
            })}
          </div>
        );
      })}
    </div>
  );

  return (
    <div className="min-h-screen flex bg-canvas text-fg">
      <a
        href="#main-content"
        className="sr-only focus:not-sr-only focus:fixed focus:top-2 focus:left-2 focus:z-50 focus:rounded focus:bg-primary focus:px-3 focus:py-2 focus:text-primary-fg text-xs font-semibold"
      >
        Skip to main content
      </a>

      {/* Desktop Sidebar */}
      <aside
        className={clsx(
          'hidden lg:w-60 shrink-0 lg:flex-col border-r border-border bg-sidebar',
          !collapsed && 'lg:flex',
        )}
      >
        <div className="h-14 flex items-center justify-between px-4 border-b border-border">
          <Link to={activeProjectId ? buildProjectPath(activeProjectId, 'overview') : '/projects'} className="flex items-center gap-2.5">
            <BrandMark subtitle="AI Incident Command" />
          </Link>
        </div>

        <div className="p-3 border-b border-border">
          <label
            htmlFor="project-selector"
            className="block text-[10px] font-semibold uppercase tracking-wider text-muted mb-1"
          >
            Active Project
          </label>
          <select
            id="project-selector"
            value={activeProjectId ?? ''}
            disabled={projects.length === 0}
            onChange={(e) => switchTo(e.target.value)}
            className="field text-xs py-1.5"
          >
            {projects.length === 0 ? (
              <option value="">No projects</option>
            ) : (
              projects.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name}
                </option>
              ))
            )}
          </select>
        </div>

        <nav aria-label="Primary" className="flex-1 p-2.5 overflow-y-auto">
          {renderNavLinks()}
        </nav>

        <div className="border-t border-border p-3 space-y-2 text-[11px]">
          <div className="flex items-center justify-between text-muted">
            <span>SSE Stream</span>
            <span className="inline-flex items-center gap-1.5">
              <span
                className={clsx(
                  'h-2 w-2 rounded-full',
                  sseStatus === 'connected'
                    ? 'bg-emerald-400'
                    : sseStatus === 'reconnecting' || sseStatus === 'connecting'
                      ? 'bg-amber-400 animate-pulse'
                      : 'bg-muted',
                )}
                aria-hidden="true"
              />
              <span className="capitalize font-mono">{sseStatus}</span>
            </span>
          </div>
          {activeProject && (
            <div className="flex items-center justify-between text-muted">
              <span>Role</span>
              <RoleBadge role={activeProject.currentUserRole} />
            </div>
          )}
        </div>
      </aside>

      {/* Mobile Drawer */}
      {mobileOpen && (
        <div className="fixed inset-0 z-50 flex lg:hidden">
          <div className="fixed inset-0 bg-black/60" onClick={() => setMobileOpen(false)} />
          <div className="relative z-10 flex w-64 flex-col bg-sidebar border-r border-border">
            <div className="h-14 flex items-center justify-between px-4 border-b border-border">
              <span className="font-bold text-sm">IncidentIQ</span>
              <button
                type="button"
                onClick={() => setMobileOpen(false)}
                aria-label="Close navigation"
                className="rounded p-1 text-muted hover:text-fg"
              >
                <X className="h-5 w-5" aria-hidden="true" />
              </button>
            </div>
            <div className="p-3 border-b border-border">
              <select
                aria-label="Mobile project"
                className="field text-xs"
                value={activeProjectId || ''}
                onChange={(e) => switchTo(e.target.value)}
              >
                {projects.map((p) => (
                  <option value={p.id} key={p.id}>
                    {p.name}
                  </option>
                ))}
              </select>
            </div>
            <nav aria-label="Mobile" className="flex-1 overflow-auto p-3">
              {renderNavLinks(() => setMobileOpen(false))}
            </nav>
          </div>
        </div>
      )}

      {/* Main Column */}
      <div className="flex-1 flex flex-col min-w-0">
        <header className="h-14 border-b border-border bg-surface px-4 flex items-center justify-between gap-2 shrink-0">
          <div className="flex items-center gap-2.5 min-w-0">
            <button
              type="button"
              className="lg:hidden rounded p-1.5 text-muted hover:bg-elevated hover:text-fg"
              onClick={() => setMobileOpen(true)}
              aria-label="Open navigation menu"
            >
              <Menu className="h-5 w-5" aria-hidden="true" />
            </button>
            <button
              type="button"
              className="hidden lg:inline-flex rounded p-1.5 text-muted hover:bg-elevated hover:text-fg"
              aria-label="Toggle navigation"
              onClick={() => {
                const next = !collapsed;
                setCollapsed(next);
                localStorage.setItem('compact-nav', next ? 'yes' : 'no');
              }}
            >
              <PanelLeft className="h-4 w-4" aria-hidden="true" />
            </button>
            <nav aria-label="Breadcrumb" className="hidden sm:flex items-center gap-1.5 text-xs text-muted truncate">
              <span className="truncate font-medium text-fg">
                {activeProject?.name || 'Workspace'}
              </span>
              {activeNavEntry && (
                <>
                  <span aria-hidden="true">/</span>
                  <span className="truncate">{activeNavEntry.label}</span>
                </>
              )}
            </nav>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => setCommandOpen(true)}
              className="hidden sm:inline-flex items-center gap-2 rounded-md border border-border bg-background px-2.5 py-1.5 text-xs text-muted hover:text-fg hover:border-border-strong transition-colors duration-150"
              aria-label="Open command palette"
            >
              <Search className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Search or jump...</span>
              <kbd className="rounded border border-border bg-elevated px-1.5 py-0.5 font-mono text-[10px] text-muted">
                ⌘K
              </kbd>
            </button>

            <span
              title={`Real-time SSE stream: ${sseStatus}`}
              className="hidden md:inline-flex items-center gap-1.5 rounded-full border border-border bg-canvas px-2.5 py-1 text-[11px] text-muted"
            >
              <span
                className={clsx(
                  'h-1.5 w-1.5 rounded-full',
                  sseStatus === 'connected'
                    ? 'bg-emerald-400'
                    : sseStatus === 'reconnecting' || sseStatus === 'connecting'
                      ? 'bg-amber-400 animate-pulse'
                      : 'bg-muted',
                )}
                aria-hidden="true"
              />
              <span>{sseStatus === 'connected' ? 'Live' : sseStatus}</span>
            </span>

            {activeProjectId ? (
              <InboxPreview key={activeProjectId + pathname} project={activeProjectId} unreadCount={unreadCount} />
            ) : (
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
            )}

            <button
              type="button"
              onClick={toggleQuick}
              className="rounded-md border border-border bg-elevated p-2 text-muted hover:text-fg"
              aria-label={resolvedScheme === 'dark' ? 'Switch to light theme' : 'Switch to dark theme'}
            >
              {resolvedScheme === 'dark' ? (
                <Sun className="h-4 w-4" aria-hidden="true" />
              ) : (
                <Moon className="h-4 w-4" aria-hidden="true" />
              )}
            </button>

            <div className="flex items-center gap-2 pl-2 border-l border-border">
              <Link to="/settings/profile" className="hidden md:block text-right hover:opacity-80">
                <p className="text-xs font-medium leading-tight">
                  {user?.firstName} {user?.lastName}
                </p>
                <p className="text-[11px] text-muted leading-tight">{user?.email}</p>
              </Link>
              <button
                type="button"
                onClick={() => void handleLogout()}
                className="rounded-md border border-border bg-elevated p-2 text-muted hover:text-red-400"
                aria-label="Sign out"
              >
                <LogOut className="h-4 w-4" aria-hidden="true" />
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

        <main id="main-content" className="flex-1 p-4 sm:p-6 overflow-x-hidden max-w-[1600px] w-full mx-auto">
          <ErrorBoundary key={pathname + activeProjectId}>
            {isLoading ? (
              <p role="status" className="text-xs text-muted p-4">
                Checking project membership...
              </p>
            ) : (
              <Outlet context={{ sseStatus, recentEvents }} />
            )}
          </ErrorBoundary>
        </main>
      </div>

      <CommandPalette
        open={commandOpen}
        onClose={() => setCommandOpen(false)}
        routes={visibleNav.map((entry) => ({
          id: entry.section,
          label: entry.label,
          group:
            entry.group === 'monitor' ? 'Telemetry & Triage' : entry.group === 'ops' ? 'Operations' : 'Workspace',
          to: resolveNavTarget(entry),
        }))}
        projects={projects}
        activeProjectId={activeProjectId}
        onSwitchProject={switchTo}
        resolvedScheme={resolvedScheme}
        onToggleTheme={toggleQuick}
      />
    </div>
  );
}
