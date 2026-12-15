import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { Bell, CheckCheck } from 'lucide-react';
import { notificationApi } from '@/lib/endpoints';
import { useState } from 'react';
import { SeverityBadge, formatRelativeTime } from '@/components/ui/Badges';
import { buildProjectPath } from '@/shared/hooks/useProjectPath';

export function InboxPreview({
  project,
  unreadCount = 0,
}: {
  project: string;
  unreadCount?: number;
}) {
  const [open, setOpen] = useState(false);
  const q = useQuery({
    queryKey: ['notifications', 'inbox', project, 'UNREAD'],
    queryFn: () => notificationApi.listInbox(project, 'UNREAD'),
    enabled: open,
  });

  return (
    <details
      className="relative"
      open={open}
      onToggle={(e) => setOpen(e.currentTarget.open)}
      onKeyDown={(e) => {
        if (e.key === 'Escape') setOpen(false);
      }}
    >
      <summary
        aria-label={`Notifications inbox (${unreadCount} unread)`}
        className="list-none cursor-pointer relative rounded-md border border-border bg-elevated p-2 text-muted hover:text-fg flex items-center gap-1"
      >
        <Bell className="h-4 w-4" aria-hidden="true" />
        {unreadCount > 0 && (
          <span className="rounded-full bg-red-500 px-1.5 py-0.2 text-[10px] font-bold text-white tabular-nums">
            {unreadCount}
          </span>
        )}
      </summary>
      {open && (
        <div className="absolute right-0 top-10 z-40 w-80 max-w-[90vw] rounded-lg border border-border bg-surface shadow-2xl text-xs">
          <div className="flex items-center justify-between border-b border-border px-3.5 py-2.5">
            <span className="font-semibold text-fg">Unread Notifications</span>
            <Link
              to="/notifications"
              onClick={() => setOpen(false)}
              className="inline-flex items-center gap-1 text-fg underline underline-offset-2 hover:opacity-80"
            >
              <CheckCheck className="h-3.5 w-3.5" aria-hidden="true" />
              Open inbox
            </Link>
          </div>
          <div className="max-h-72 overflow-y-auto divide-y divide-border/70">
            {q.isPending ? (
              <p className="p-3.5 text-muted">Loading inbox...</p>
            ) : q.error ? (
              <p role="alert" className="p-3.5 text-red-400">
                {(q.error as Error).message}
              </p>
            ) : !q.data?.content.length ? (
              <p className="p-4 text-center text-muted">All caught up — no unread alerts.</p>
            ) : (
              q.data.content.slice(0, 6).map((n) => (
                <Link
                  key={n.id}
                  onClick={() => setOpen(false)}
                  to={
                    n.incidentId
                      ? buildProjectPath(n.projectId || project, `incidents/${n.incidentId}`)
                      : '/notifications'
                  }
                  className="block p-3 hover:bg-elevated/60 space-y-1 transition-colors"
                >
                  <div className="flex items-center justify-between gap-2">
                    <SeverityBadge severity={n.severity} />
                    <span className="text-[11px] text-muted tabular-nums">
                      {formatRelativeTime(n.createdAt)}
                    </span>
                  </div>
                  <p className="font-medium text-fg line-clamp-2">{n.title}</p>
                </Link>
              ))
            )}
          </div>
        </div>
      )}
    </details>
  );
}
