import { useParams } from 'react-router-dom';
import { useProject } from '@/context/ProjectContext';

export function useResolvedProjectId(): string | null {
  const { projectId } = useParams<{ projectId?: string }>();
  const { activeProjectId } = useProject();
  return projectId ?? activeProjectId;
}

export function buildProjectPath(projectId: string | null | undefined, section: string): string {
  const cleanSection = section.replace(/^\/+/, '');
  if (!projectId) {
    return '/projects';
  }
  return `/projects/${projectId}/${cleanSection}`;
}
