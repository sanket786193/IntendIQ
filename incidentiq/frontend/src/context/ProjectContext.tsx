import React, { createContext, useContext, useEffect, useRef, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { useAuth } from '@/context/AuthContext';
import { projectApi } from '@/lib/endpoints';
import type { ProjectSummary } from '@/types/api';

interface ProjectContextValue {
  projects: ProjectSummary[];
  activeProject: ProjectSummary | null;
  activeProjectId: string | null;
  setActiveProjectId: (id: string) => void;
  isLoading: boolean;
  refetchProjects: () => Promise<unknown>;
}

const ProjectContext = createContext<ProjectContextValue | undefined>(undefined);
const ACTIVE_PROJECT_KEY = 'iiq_active_project';

export function ProjectProvider({ children }: { children: React.ReactNode }) {
  const { isAuthenticated, user } = useAuth();
  const wasAuthenticated = useRef(false);
  const [selectedId, setSelectedId] = useState<string | null>(() => {
    try {
      return localStorage.getItem(ACTIVE_PROJECT_KEY);
    } catch {
      return null;
    }
  });

  useEffect(() => {
    if (isAuthenticated) {
      wasAuthenticated.current = true;
    } else if (wasAuthenticated.current) {
      wasAuthenticated.current = false;
      setSelectedId(null);
      try {
        localStorage.removeItem(ACTIVE_PROJECT_KEY);
      } catch {
        // ignore
      }
    }
  }, [isAuthenticated]);

  const query = useQuery({
    queryKey: ['projects', user?.id],
    queryFn: () => projectApi.list(),
    enabled: isAuthenticated,
    staleTime: 30_000,
  });

  const projects = query.data?.content ?? [];
  const activeProject = projects.find((p) => p.id === selectedId) ?? projects[0] ?? null;

  useEffect(() => {
    if (activeProject && activeProject.id !== selectedId) {
      setSelectedId(activeProject.id);
      try {
        localStorage.setItem(ACTIVE_PROJECT_KEY, activeProject.id);
      } catch {
        // ignore
      }
    }
  }, [activeProject, selectedId]);

  const setActiveProjectId = (id: string) => {
    setSelectedId(id);
    try {
      localStorage.setItem(ACTIVE_PROJECT_KEY, id);
    } catch {
      // ignore
    }
  };

  return (
    <ProjectContext.Provider
      value={{
        projects,
        activeProject,
        activeProjectId: activeProject?.id ?? null,
        setActiveProjectId,
        isLoading: query.isLoading,
        refetchProjects: () => query.refetch(),
      }}
    >
      {children}
    </ProjectContext.Provider>
  );
}

export function useProject() {
  const ctx = useContext(ProjectContext);
  if (!ctx) throw new Error('useProject must be used inside ProjectProvider');
  return ctx;
}
