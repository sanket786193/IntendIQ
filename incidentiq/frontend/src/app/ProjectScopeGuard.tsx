import { useEffect } from 'react';
import { Navigate, Outlet, useLocation, useParams } from 'react-router-dom';
import { useProject } from '@/context/ProjectContext';
import { LoadingPanel } from '@/components/ui/DataState';

export function ProjectScopeGuard({ requiresManage = false }: { requiresManage?: boolean }) {
  const { projectId } = useParams<{ projectId: string }>();
  const { projects, activeProjectId, setActiveProjectId, isLoading } = useProject();

  const target = projects.find((p) => p.id === projectId);

  useEffect(() => {
    if (target && projectId && activeProjectId !== projectId) {
      setActiveProjectId(projectId);
    }
  }, [target, projectId, activeProjectId, setActiveProjectId]);

  if (isLoading || (target && activeProjectId !== projectId)) {
    return <LoadingPanel label="Checking project membership..." />;
  }

  if (!target) {
    return <Navigate to="/forbidden" replace />;
  }

  if (requiresManage && !['OWNER', 'MAINTAINER'].includes(target.currentUserRole)) {
    return <Navigate to="/forbidden" replace />;
  }

  return <Outlet />;
}

export function LegacyProjectRedirect({
  section,
  paramKey,
}: {
  section: string;
  paramKey?: string;
}) {
  const params = useParams<Record<string, string>>();
  const location = useLocation();
  const { activeProjectId, isLoading } = useProject();

  if (isLoading) {
    return <LoadingPanel label="Resolving active project..." />;
  }

  if (!activeProjectId) {
    return <Navigate to="/projects" replace />;
  }

  const suffix = paramKey && params[paramKey] ? `/${encodeURIComponent(params[paramKey]!)}` : '';

  return (
    <Navigate
      to={`/projects/${activeProjectId}/${section}${suffix}${location.search}${location.hash}`}
      replace
    />
  );
}
