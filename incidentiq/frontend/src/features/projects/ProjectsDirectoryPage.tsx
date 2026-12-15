import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { type ColumnDef } from '@tanstack/react-table';
import { Archive, FolderPlus, RotateCcw, Rocket } from 'lucide-react';
import { useAuth } from '@/context/AuthContext';
import { useProject } from '@/context/ProjectContext';
import { projectApi } from '@/lib/endpoints';
import { ApiError } from '@/lib/apiClient';
import type { ProjectSummary } from '@/types/api';
import { Card, RoleBadge, StatusBadge, formatDateTime } from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, LoadingPanel, PageHeader } from '@/components/ui/DataState';
import { ConfirmDialog } from '@/shared/components/ConfirmDialog';
import { DataTable } from '@/shared/components/DataTable';
import { buildProjectPath } from '@/shared/hooks/useProjectPath';

export function ProjectsDirectoryPage() {
  const { user } = useAuth();
  const { setActiveProjectId, refetchProjects } = useProject();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [confirmProject, setConfirmProject] = useState<{ project: ProjectSummary; verb: 'archive' | 'restore' } | null>(null);

  const activeQuery = useQuery({
    queryKey: ['projects', user?.id],
    queryFn: () => projectApi.list('ACTIVE'),
  });

  const archivedQuery = useQuery({
    queryKey: ['projects', 'archived'],
    queryFn: () => projectApi.list('ARCHIVED'),
  });

  const createMut = useMutation({
    mutationFn: () => projectApi.create({ name: name.trim(), description: description.trim() || undefined }),
    onSuccess: (created) => {
      setName('');
      setDescription('');
      setError(null);
      setActiveProjectId(created.id);
      void refetchProjects();
      void queryClient.invalidateQueries({ queryKey: ['projects'] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Failed to create project'),
  });

  const stateMut = useMutation({
    mutationFn: ({ id, verb }: { id: string; verb: 'archive' | 'restore' }) =>
      verb === 'archive' ? projectApi.archive(id) : projectApi.restore(id),
    onSuccess: () => {
      setConfirmProject(null);
      setError(null);
      void refetchProjects();
      void queryClient.invalidateQueries({ queryKey: ['projects'] });
    },
    onError: (err) => {
      setConfirmProject(null);
      setError(err instanceof ApiError ? err.message : 'Project state change failed');
    },
  });

  const rows = [
    ...(activeQuery.data?.content ?? []).filter((p) => p.status === 'ACTIVE'),
    ...(archivedQuery.data?.content ?? []),
  ];

  return (
    <div className="space-y-5">
      <PageHeader
        title="Projects Directory"
        subtitle="Switch tenant workspaces, provision new monitoring projects, or archive inactive environments"
        actions={
          <Link to="/onboarding" className="secondary">
            <Rocket className="h-3.5 w-3.5 text-fg" aria-hidden="true" />
            <span>Guided Setup</span>
          </Link>
        }
      />

      {error && <ErrorPanel message={error} />}

      <Card>
        <h2 className="text-sm font-semibold mb-3">Create Monitoring Project</h2>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            createMut.mutate();
          }}
          className="grid grid-cols-1 sm:grid-cols-3 gap-2.5"
        >
          <input
            className="field text-xs"
            placeholder="Project name (e.g., Core Payments)"
            aria-label="Project name"
            required
            maxLength={150}
            value={name}
            onChange={(e) => setName(e.target.value)}
          />
          <input
            className="field text-xs"
            placeholder="Description (optional)"
            aria-label="Project description"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
          />
          <button type="submit" disabled={createMut.isPending} className="primary justify-center">
            <FolderPlus className="h-3.5 w-3.5" aria-hidden="true" />
            <span>{createMut.isPending ? 'Creating...' : 'Create Project'}</span>
          </button>
        </form>
      </Card>

      {activeQuery.isLoading || archivedQuery.isLoading ? (
        <LoadingPanel label="Loading projects..." />
      ) : activeQuery.isError || archivedQuery.isError ? (
        <ErrorPanel message={((activeQuery.error || archivedQuery.error) as Error).message} />
      ) : rows.length === 0 ? (
        <EmptyPanel title="No projects yet" description="Create your first monitoring project above." />
      ) : (
        <DataTable<ProjectSummary>
          caption="Projects directory"
          data={rows}
          columns={[
            {
              accessorKey: 'name',
              header: 'Project',
              cell: ({ row: { original: p } }) => (
                <div>
                  <p className="font-semibold text-fg">{p.name}</p>
                  {p.description && <p className="text-[11px] text-muted">{p.description}</p>}
                </div>
              ),
            },
            {
              accessorKey: 'slug',
              header: 'Slug',
              cell: ({ row: { original: p } }) => <span className="font-mono text-muted">{p.slug}</span>,
            },
            {
              accessorKey: 'currentUserRole',
              header: 'Role',
              cell: ({ row: { original: p } }) => <RoleBadge role={p.currentUserRole} />,
            },
            {
              accessorKey: 'status',
              header: 'Status',
              cell: ({ row: { original: p } }) => <StatusBadge status={p.status} />,
            },
            {
              accessorKey: 'createdAt',
              header: 'Created',
              cell: ({ row: { original: p } }) => (
                <span className="tabular-nums text-muted">{formatDateTime(p.createdAt)}</span>
              ),
            },
            {
              id: 'actions',
              header: 'Actions',
              enableSorting: false,
              cell: ({ row: { original: p } }) => (
                <div className="flex justify-end gap-2 whitespace-nowrap">
                  {p.status === 'ACTIVE' && (
                    <button
                      type="button"
                      onClick={() => {
                        setActiveProjectId(p.id);
                        navigate(buildProjectPath(p.id, 'overview'));
                      }}
                      className="primary"
                    >
                      Open
                    </button>
                  )}
                  {p.currentUserRole === 'OWNER' && (
                    <button
                      type="button"
                      disabled={stateMut.isPending}
                      onClick={() =>
                        setConfirmProject({
                          project: p,
                          verb: p.status === 'ACTIVE' ? 'archive' : 'restore',
                        })
                      }
                      className="secondary"
                    >
                      {p.status === 'ACTIVE' ? (
                        <>
                          <Archive className="h-3 w-3" aria-hidden="true" /> Archive
                        </>
                      ) : (
                        <>
                          <RotateCcw className="h-3 w-3" aria-hidden="true" /> Restore
                        </>
                      )}
                    </button>
                  )}
                </div>
              ),
            },
          ] as ColumnDef<ProjectSummary, unknown>[]}
        />
      )}

      <ConfirmDialog
        open={confirmProject !== null}
        title={`${confirmProject?.verb === 'archive' ? 'Archive' : 'Restore'} ${confirmProject?.project.name}?`}
        description={
          confirmProject?.verb === 'archive'
            ? 'Archiving suspends ingestion and active operations while preserving audit records.'
            : 'Restoring reactivates this project workspace.'
        }
        confirmLabel={confirmProject?.verb === 'archive' ? 'Archive Project' : 'Restore Project'}
        variant={confirmProject?.verb === 'archive' ? 'danger' : 'primary'}
        pending={stateMut.isPending}
        onConfirm={() =>
          confirmProject &&
          stateMut.mutate({ id: confirmProject.project.id, verb: confirmProject.verb })
        }
        onCancel={() => setConfirmProject(null)}
      />
    </div>
  );
}
