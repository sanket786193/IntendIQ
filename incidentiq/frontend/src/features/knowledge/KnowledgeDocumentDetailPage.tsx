import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, CheckCircle2, Edit3, RefreshCw, Trash2 } from 'lucide-react';
import { useProject } from '@/context/ProjectContext';
import { knowledgeApi } from '@/lib/endpoints';
import { ApiError } from '@/lib/apiClient';
import { Card, StatusBadge, formatDateTime } from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, LoadingPanel, PageHeader, PaginationBar } from '@/components/ui/DataState';
import { ConfirmDialog } from '@/shared/components/ConfirmDialog';
import { buildProjectPath, useResolvedProjectId } from '@/shared/hooks/useProjectPath';

export function KnowledgeDocumentDetailPage() {
  const { documentId } = useParams<{ documentId: string }>();
  const { activeProject } = useProject();
  const projectId = useResolvedProjectId();
  const navigate = useNavigate();
  const queryClient = useQueryClient();

  const isMaintainer =
    activeProject?.currentUserRole === 'OWNER' || activeProject?.currentUserRole === 'MAINTAINER';
  const [chunkPage, setChunkPage] = useState(0);
  const [confirmDeleteOpen, setConfirmDeleteOpen] = useState(false);
  const [editing, setEditing] = useState(false);
  const [editTitle, setEditTitle] = useState('');
  const [editDescription, setEditDescription] = useState('');
  const [error, setError] = useState<string | null>(null);

  const docQuery = useQuery({
    queryKey: ['knowledge', projectId, 'doc', documentId],
    queryFn: () => knowledgeApi.getDocument(projectId!, documentId!),
    enabled: Boolean(projectId && documentId),
  });

  useEffect(() => {
    if (docQuery.data) {
      setEditTitle(docQuery.data.title || '');
      setEditDescription(docQuery.data.description || '');
    }
  }, [docQuery.data]);

  const updateMut = useMutation({
    mutationFn: () =>
      knowledgeApi.updateDocument(projectId!, documentId!, {
        title: editTitle.trim(),
        description: editDescription.trim(),
        expectedVersion: docQuery.data?.version,
      }),
    onSuccess: () => {
      setEditing(false);
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['knowledge', projectId] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Update failed'),
  });

  const versionsQuery = useQuery({
    queryKey: ['knowledge', projectId, 'doc', documentId, 'versions'],
    queryFn: () => knowledgeApi.listVersions(projectId!, documentId!),
    enabled: Boolean(projectId && documentId),
  });

  const chunksQuery = useQuery({
    queryKey: ['knowledge', projectId, 'doc', documentId, 'chunks', chunkPage],
    queryFn: () => knowledgeApi.listChunks(projectId!, documentId!, chunkPage, 20),
    enabled: Boolean(projectId && documentId),
  });

  const verifyMut = useMutation({
    mutationFn: (status: string) => knowledgeApi.verifyDocument(projectId!, documentId!, status),
    onSuccess: () => {
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['knowledge', projectId] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Verification failed'),
  });

  const reindexMut = useMutation({
    mutationFn: () => knowledgeApi.reindexDocument(projectId!, documentId!),
    onSuccess: () => {
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['knowledge', projectId] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Reindex failed'),
  });

  const deleteMut = useMutation({
    mutationFn: () => knowledgeApi.deleteDocument(projectId!, documentId!),
    onSuccess: () => {
      setConfirmDeleteOpen(false);
      void queryClient.invalidateQueries({ queryKey: ['knowledge', projectId] });
      navigate(buildProjectPath(projectId, 'knowledge'));
    },
    onError: (err) => {
      setConfirmDeleteOpen(false);
      setError(err instanceof ApiError ? err.message : 'Deletion failed');
    },
  });

  if (!projectId || !documentId) {
    return <EmptyPanel title="No document selected" description="Select a document from Knowledge Base." />;
  }
  if (docQuery.isLoading) return <LoadingPanel label="Loading knowledge document..." />;
  if (docQuery.isError) return <ErrorPanel message={(docQuery.error as Error).message} />;

  const doc = docQuery.data!;

  return (
    <div className="space-y-5">
      <div className="space-y-2">
        <Link
          to={buildProjectPath(projectId, 'knowledge')}
          className="inline-flex items-center gap-1.5 text-xs text-muted hover:text-fg hover:underline"
        >
          <ArrowLeft className="h-3.5 w-3.5" aria-hidden="true" />
          Back to Knowledge Base
        </Link>
        <PageHeader
          title={doc.title}
          subtitle={`${doc.documentType} • ${doc.category} • ${doc.sourceType}${doc.sourceFilename ? ` (${doc.sourceFilename})` : ''}`}
          actions={
            <div className="flex flex-wrap items-center gap-2">
              <StatusBadge status={doc.status} />
              <StatusBadge status={doc.verificationStatus} />
              {isMaintainer && (
                <>
                  <button
                    type="button"
                    className="secondary"
                    onClick={() => setEditing((v) => !v)}
                  >
                    <Edit3 className="h-3.5 w-3.5" aria-hidden="true" />
                    <span>Edit</span>
                  </button>
                  <button
                    type="button"
                    className="secondary"
                    disabled={verifyMut.isPending}
                    onClick={() => verifyMut.mutate('VERIFIED')}
                  >
                    <CheckCircle2 className="h-3.5 w-3.5 text-emerald-400" aria-hidden="true" />
                    <span>Mark Verified</span>
                  </button>
                  <button
                    type="button"
                    className="secondary"
                    disabled={reindexMut.isPending}
                    onClick={() => reindexMut.mutate()}
                  >
                    <RefreshCw className="h-3.5 w-3.5 text-fg" aria-hidden="true" />
                    <span>Reindex</span>
                  </button>
                  <button
                    type="button"
                    className="danger"
                    disabled={deleteMut.isPending}
                    onClick={() => setConfirmDeleteOpen(true)}
                  >
                    <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                    <span>Delete</span>
                  </button>
                </>
              )}
            </div>
          }
        />
      </div>

      {error && <ErrorPanel message={error} />}

      {editing && isMaintainer && (
        <Card className="space-y-3">
          <h2 className="text-sm font-semibold">Edit Document Metadata</h2>
          <form
            className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs"
            onSubmit={(e) => {
              e.preventDefault();
              updateMut.mutate();
            }}
          >
            <label className="space-y-1 text-muted">
              <span>Document Title</span>
              <input
                className="field"
                required
                value={editTitle}
                onChange={(e) => setEditTitle(e.target.value)}
              />
            </label>
            <label className="space-y-1 text-muted">
              <span>Description</span>
              <input
                className="field"
                value={editDescription}
                onChange={(e) => setEditDescription(e.target.value)}
              />
            </label>
            <div className="sm:col-span-2 flex gap-2">
              <button type="submit" disabled={updateMut.isPending} className="primary">
                Save Metadata
              </button>
              <button type="button" className="secondary" onClick={() => setEditing(false)}>
                Cancel
              </button>
            </div>
          </form>
        </Card>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-4">
        <Card className="space-y-3 text-xs">
          <h2 className="text-sm font-semibold">Revision History</h2>
          {versionsQuery.isPending ? (
            <p className="text-muted">Loading revisions...</p>
          ) : (versionsQuery.data ?? []).length === 0 ? (
            <p className="text-muted">No versions indexed.</p>
          ) : (
            <div className="space-y-2">
              {versionsQuery.data!.map((v) => (
                <div key={v.id} className="rounded border border-border bg-canvas p-2.5 space-y-1">
                  <div className="flex items-center justify-between">
                    <span className="font-mono font-semibold">Revision {v.revision}</span>
                    <StatusBadge status={v.status || 'UNKNOWN'} />
                  </div>
                  <p className="text-[11px] text-muted tabular-nums">
                    {v.indexedAt ? `Indexed ${formatDateTime(v.indexedAt)}` : 'Pending indexing'}
                  </p>
                </div>
              ))}
            </div>
          )}
        </Card>

        <Card className="lg:col-span-2 space-y-3">
          <h2 className="text-sm font-semibold">Indexed Semantic Chunks</h2>
          {chunksQuery.isPending ? (
            <LoadingPanel label="Loading chunks..." />
          ) : (chunksQuery.data?.content ?? []).length === 0 ? (
            <EmptyPanel title="No indexed chunks" description="Reindex or wait for embedding worker completion." />
          ) : (
            <>
              <div className="space-y-2.5">
                {chunksQuery.data!.content.map((c) => (
                  <article key={c.id} className="rounded border border-border bg-canvas p-3 space-y-1.5 text-xs">
                    <div className="flex items-center justify-between text-muted font-mono text-[11px]">
                      <span className="text-fg font-semibold">
                        {c.sectionHeading || `Chunk #${c.chunkIndex}`}
                      </span>
                      <span>Tokens: {c.tokenCount ?? '—'}</span>
                    </div>
                    <pre className="whitespace-pre-wrap font-mono text-xs text-fg">{c.content}</pre>
                  </article>
                ))}
              </div>
              <PaginationBar
                page={chunkPage}
                totalPages={chunksQuery.data?.totalPages}
                onPageChange={setChunkPage}
              />
            </>
          )}
        </Card>
      </div>

      <ConfirmDialog
        open={confirmDeleteOpen}
        title="Delete Knowledge Document?"
        description={`Remove "${doc.title}" and purge all vector chunks so deleted documents never appear in future RAG searches?`}
        confirmLabel="Delete Document"
        pending={deleteMut.isPending}
        onConfirm={() => deleteMut.mutate()}
        onCancel={() => setConfirmDeleteOpen(false)}
      />
    </div>
  );
}
