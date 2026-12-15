import { Link } from 'react-router-dom';
import { AlertOctagon, ShieldOff } from 'lucide-react';
import { buildProjectPath } from '@/shared/hooks/useProjectPath';

function safeStoredProjectId(): string | null {
  try {
    return localStorage.getItem('iiq_active_project');
  } catch {
    return null;
  }
}

export function ForbiddenPage() {
  const projectId = safeStoredProjectId();
  const home = projectId ? buildProjectPath(projectId, 'overview') : '/projects';
  return (
    <div className="min-h-[60vh] flex items-center justify-center px-4">
      <div className="max-w-md w-full rounded-xl border border-border bg-surface p-6 text-center space-y-3 shadow-lg">
        <div className="mx-auto flex h-10 w-10 items-center justify-center rounded-full bg-red-500/15 text-red-400">
          <ShieldOff className="h-5 w-5" aria-hidden="true" />
        </div>
        <p className="font-mono text-xs uppercase tracking-wider text-red-400">403 &bull; Access Denied</p>
        <h1 className="text-lg font-bold">Insufficient Project Permissions</h1>
        <p className="text-xs text-muted leading-relaxed">
          You do not belong to the requested project or your current project role does not permit this
          operation. Contact a project owner to request access.
        </p>
        <div className="flex justify-center gap-2 pt-2">
          <Link to={home} className="primary">
            Return to Overview
          </Link>
          <Link to="/projects" className="secondary">
            Switch Project
          </Link>
        </div>
      </div>
    </div>
  );
}

export function NotFoundPage() {
  const projectId = safeStoredProjectId();
  const home = projectId ? buildProjectPath(projectId, 'overview') : '/dashboard';
  return (
    <div className="min-h-[60vh] flex items-center justify-center px-4">
      <div className="max-w-md w-full rounded-xl border border-border bg-surface p-6 text-center space-y-3 shadow-lg">
        <div className="mx-auto flex h-10 w-10 items-center justify-center rounded-full bg-amber-500/15 text-amber-400">
          <AlertOctagon className="h-5 w-5" aria-hidden="true" />
        </div>
        <p className="font-mono text-xs uppercase tracking-wider text-amber-400">404 &bull; Route Not Found</p>
        <h1 className="text-lg font-bold">Page not found</h1>
        <p className="text-xs text-muted leading-relaxed">
          The requested IncidentIQ console view does not exist or has moved.
        </p>
        <Link to={home} className="primary">
          Return to Dashboard
        </Link>
      </div>
    </div>
  );
}
