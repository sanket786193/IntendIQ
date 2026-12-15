import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { BookPlus, CheckCircle2, RefreshCw, Search, Trash2, Upload } from 'lucide-react';
import { useProject } from '@/context/ProjectContext';
import { knowledgeApi } from '@/lib/endpoints';
import { ApiError } from '@/lib/apiClient';
import { Card, StatusBadge, formatDateTime } from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, LoadingPanel, PageHeader } from '@/components/ui/DataState';
import { ConfirmDialog } from '@/shared/components/ConfirmDialog';
import { DocumentPreview } from '@/features/DocumentPreview';
import { History } from '@/features/History';
import { buildProjectPath, useResolvedProjectId } from '@/shared/hooks/useProjectPath';
import { FeatureDiscoveryBanner } from '@/shared/components/FeatureDiscoveryBanner';

export function KnowledgeBasePage() {
  const { activeProject } = useProject();
  const projectId = useResolvedProjectId();
  const queryClient = useQueryClient();

  const canManage = activeProject?.currentUserRole !== 'VIEWER';
  const isMaintainer =
    activeProject?.currentUserRole === 'OWNER' || activeProject?.currentUserRole === 'MAINTAINER';

  const [title, setTitle] = useState('');
  const [docType, setDocType] = useState('RUNBOOK');
  const [content, setContent] = useState('');
  const [searchQuery, setSearchQuery] = useState('');
  const [searchStrategy, setSearchStrategy] = useState<'HYBRID' | 'SEMANTIC' | 'KEYWORD'>('HYBRID');
  const [error, setError] = useState<string | null>(null);
  const [deleteTargetId, setDeleteTargetId] = useState<string | null>(null);

  const docsQuery = useQuery({
    queryKey: ['knowledge', projectId, 'docs'],
    queryFn: () => knowledgeApi.listDocuments(projectId!),
    enabled: Boolean(projectId),
  });

  const statsQuery = useQuery({
    queryKey: ['knowledge', projectId, 'stats'],
    queryFn: () => knowledgeApi.statistics(projectId!),
    enabled: Boolean(projectId),
  });

  const createTextMut = useMutation({
    mutationFn: () =>
      knowledgeApi.createTextDocument(projectId!, {
        title: title.trim(),
        documentType: docType,
        category: 'GENERAL',
        content,
      }),
    onSuccess: () => {
      setTitle('');
      setContent('');
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['knowledge', projectId] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Failed to ingest knowledge document'),
  });

  const uploadMut = useMutation({
    mutationFn: (file: File) => {
      const fd = new FormData();
      fd.append('file', file);
      fd.append('documentType', docType);
      fd.append('category', 'GENERAL');
      return knowledgeApi.uploadFile(projectId!, fd);
    },
    onSuccess: () => {
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['knowledge', projectId] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Upload failed'),
  });

  const searchMut = useMutation({
    mutationFn: () =>
      knowledgeApi.search(projectId!, {
        query: searchQuery.trim(),
        strategy: searchStrategy,
        topK: 5,
      }),
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Search failed'),
  });

  const verifyMut = useMutation({
    mutationFn: (docId: string) => knowledgeApi.verifyDocument(projectId!, docId, 'VERIFIED'),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['knowledge', projectId] }),
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Verification failed'),
  });

  const reindexMut = useMutation({
    mutationFn: (docId: string) => knowledgeApi.reindexDocument(projectId!, docId),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['knowledge', projectId] }),
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Reindex failed'),
  });

  const deleteMut = useMutation({
    mutationFn: (docId: string) => knowledgeApi.deleteDocument(projectId!, docId),
    onSuccess: () => {
      setDeleteTargetId(null);
      void queryClient.invalidateQueries({ queryKey: ['knowledge', projectId] });
    },
    onError: (err) => {
      setDeleteTargetId(null);
      setError(err instanceof ApiError ? err.message : 'Deletion failed');
    },
  });

  if (!projectId) {
    return <EmptyPanel title="No project selected" description="Select a project first." />;
  }

  return (
    <div className="space-y-5">
      <PageHeader
        title="Knowledge Base & Hybrid RAG"
        subtitle="Runbooks, postmortems & engineering guides indexed into pgvector + PostgreSQL TSVECTOR"
        actions={
          statsQuery.data && (
            <div className="flex flex-wrap gap-3 text-xs text-muted tabular-nums rounded-md border border-border bg-surface px-3 py-1.5">
              <span>
                Indexed: <strong className="text-fg">{statsQuery.data.indexedDocuments}</strong>
              </span>
              <span>
                Chunks: <strong className="text-fg">{statsQuery.data.totalActiveChunks}</strong>
              </span>
              <span>
                Queries: <strong className="text-fg">{statsQuery.data.totalRetrievalQueries}</strong>
              </span>
            </div>
          )
        }
      />

      {error && <ErrorPanel message={error} />}

      <FeatureDiscoveryBanner
        storageKey="rag"
        title="How Hybrid Search Works"
        summary="Uploaded guides chunk by heading, embed into pgvector, and merge vector + keyword matches via Reciprocal Rank Fusion."
        docHref="/docs/knowledge-base"
        docLabel="RAG guide"
      />

      <History project={projectId} jobs manage={isMaintainer} />

      {/* Hybrid Search */}
      <Card className="space-y-3">
        <h2 className="text-sm font-semibold">Interactive RAG Retrieval Testbed</h2>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (searchQuery.trim()) searchMut.mutate();
          }}
          className="flex flex-col sm:flex-row gap-2"
        >
          <div className="relative flex-1">
            <Search className="h-3.5 w-3.5 text-muted absolute left-3 top-2.5" aria-hidden="true" />
            <input
              aria-label="RAG search query"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="e.g., HikariPool-1 SQLTransientConnectionException pg_stat_activity"
              className="field pl-8 text-xs"
            />
          </div>
          <select
            aria-label="Retrieval strategy"
            value={searchStrategy}
            onChange={(e) => setSearchStrategy(e.target.value as 'HYBRID' | 'SEMANTIC' | 'KEYWORD')}
            className="field w-auto text-xs font-semibold"
          >
            <option value="HYBRID">HYBRID (RRF)</option>
            <option value="SEMANTIC">SEMANTIC (pgvector)</option>
            <option value="KEYWORD">KEYWORD (TSVECTOR)</option>
          </select>
          <button type="submit" disabled={searchMut.isPending} className="primary px-4">
            {searchMut.isPending ? 'Searching...' : 'Retrieve'}
          </button>
        </form>

        {searchMut.data && (
          <div className="space-y-2 pt-2 border-t border-border/70">
            <p className="text-[11px] text-muted tabular-nums">
              Strategy: <strong>{searchMut.data.strategy}</strong> &bull; Semantic hits:{' '}
              {searchMut.data.semanticHits} &bull; Keyword hits: {searchMut.data.keywordHits} &bull;{' '}
              {searchMut.data.retrievalDurationMs}ms
              {searchMut.data.degraded && ' (degraded to keyword fallback)'}
            </p>
            {searchMut.data.results.length === 0 ? (
              <p className="text-xs text-muted">No matching grounded chunks found.</p>
            ) : (
              searchMut.data.results.map((r) => (
                <div key={r.chunkId} className="rounded border border-border bg-canvas p-3 text-xs space-y-1.5">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <Link
                      to={buildProjectPath(projectId, `knowledge/${r.documentId}`)}
                      className="font-semibold text-fg underline-offset-2 hover:underline"
                    >
                      #{r.rank} {r.title} {r.section ? `(${r.section})` : ''}
                    </Link>
                    <div className="flex items-center gap-2">
                      <StatusBadge status={r.verificationStatus} />
                      <span className="font-mono text-[11px] text-muted tabular-nums">
                        {r.matchSource} &bull; {r.score.toFixed(4)}
                      </span>
                    </div>
                  </div>
                  <p className="text-muted whitespace-pre-line">{r.excerpt}</p>
                  <p className="text-[11px] text-muted">
                    {r.sourceType} / Revision {r.revision} (score represents relative retrieval rank)
                  </p>
                  <DocumentPreview project={projectId} id={r.documentId} />
                </div>
              ))
            )}
          </div>
        )}
      </Card>

      {/* Create & Upload */}
      {canManage && (
        <Card className="space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <h2 className="text-sm font-semibold">Ingest Knowledge Document</h2>
            <label className="secondary cursor-pointer">
              <Upload className="h-3.5 w-3.5 text-fg" aria-hidden="true" />
              <span>Upload TXT / MD / PDF / DOCX</span>
              <input
                type="file"
                accept=".txt,.md,.pdf,.docx"
                className="hidden"
                onChange={(e) => {
                  const file = e.target.files?.[0];
                  if (file) {
                    uploadMut.mutate(file);
                    e.target.value = '';
                  }
                }}
              />
            </label>
          </div>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              createTextMut.mutate();
            }}
            className="space-y-3"
          >
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
              <input
                required
                aria-label="Document title"
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                placeholder="Runbook title..."
                className="field sm:col-span-2 text-xs"
              />
              <select
                aria-label="Document type"
                value={docType}
                onChange={(e) => setDocType(e.target.value)}
                className="field text-xs"
              >
                <option value="RUNBOOK">RUNBOOK</option>
                <option value="POSTMORTEM">POSTMORTEM</option>
                <option value="TROUBLESHOOTING_GUIDE">TROUBLESHOOTING_GUIDE</option>
                <option value="TECHNICAL_DOCUMENT">TECHNICAL_DOCUMENT</option>
              </select>
            </div>
            <textarea
              required
              rows={3}
              aria-label="Markdown or text content"
              value={content}
              onChange={(e) => setContent(e.target.value)}
              placeholder={'# Symptoms\n...\n# Remediation\n...'}
              className="field text-xs font-mono"
            />
            <button type="submit" disabled={createTextMut.isPending} className="primary">
              <BookPlus className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Save & Queue Embedding</span>
            </button>
          </form>
        </Card>
      )}

      {/* Documents Table */}
      {docsQuery.isLoading ? (
        <LoadingPanel label="Loading knowledge documents..." />
      ) : docsQuery.isError ? (
        <ErrorPanel message={(docsQuery.error as Error).message} />
      ) : (docsQuery.data?.content ?? []).length === 0 ? (
        <EmptyPanel
          title="No knowledge documents yet"
          description="Add runbooks or resolve incidents to populate project RAG knowledge."
        />
      ) : (
        <Card className="p-0 overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b border-border bg-elevated/70 text-[11px] font-semibold uppercase text-muted">
                <tr>
                  <th className="px-4 py-3">Title & Revision</th>
                  <th className="px-4 py-3">Type</th>
                  <th className="px-4 py-3">Index Status</th>
                  <th className="px-4 py-3">Verification</th>
                  <th className="px-4 py-3">Updated</th>
                  {isMaintainer && <th className="px-4 py-3 text-right">Actions</th>}
                </tr>
              </thead>
              <tbody className="divide-y divide-border/80">
                {docsQuery.data!.content.map((d) => (
                  <tr key={d.id} className="hover:bg-elevated/40">
                    <td className="px-4 py-3 font-medium space-y-1">
                      <Link
                        to={buildProjectPath(projectId, `knowledge/${d.id}`)}
                        className="text-fg underline-offset-2 hover:underline font-semibold"
                      >
                        {d.title}
                      </Link>
                      <p className="text-[11px] text-muted">
                        {d.environment || 'All env'} {d.lastIndexedAt ? `• Indexed ${formatDateTime(d.lastIndexedAt)}` : ''}
                      </p>
                      <DocumentPreview project={projectId} id={d.id} />
                    </td>
                    <td className="px-4 py-3 font-mono text-[11px] text-muted">{d.documentType}</td>
                    <td className="px-4 py-3">
                      <StatusBadge status={d.status} />
                    </td>
                    <td className="px-4 py-3">
                      <StatusBadge status={d.verificationStatus} />
                    </td>
                    <td className="px-4 py-3 text-muted tabular-nums whitespace-nowrap">
                      {formatDateTime(d.updatedAt)}
                    </td>
                    {isMaintainer && (
                      <td className="px-4 py-3 text-right space-x-1.5 whitespace-nowrap">
                        <button
                          type="button"
                          onClick={() => verifyMut.mutate(d.id)}
                          title="Mark Verified"
                          aria-label={`Verify ${d.title}`}
                          className="rounded border border-border p-1.5 hover:text-emerald-400"
                        >
                          <CheckCircle2 className="h-3.5 w-3.5" aria-hidden="true" />
                        </button>
                        <button
                          type="button"
                          onClick={() => reindexMut.mutate(d.id)}
                          title="Reindex"
                          aria-label={`Reindex ${d.title}`}
                          className="rounded border border-border p-1.5 text-muted hover:text-fg"
                        >
                          <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
                        </button>
                        <button
                          type="button"
                          onClick={() => setDeleteTargetId(d.id)}
                          title="Delete"
                          aria-label={`Delete ${d.title}`}
                          className="rounded border border-border p-1.5 hover:text-red-400"
                        >
                          <Trash2 className="h-3.5 w-3.5" aria-hidden="true" />
                        </button>
                      </td>
                    )}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      )}

      <ConfirmDialog
        open={deleteTargetId !== null}
        title="Delete Knowledge Document?"
        description="Deleting removes this document and all embedded pgvector chunks from future retrieval."
        confirmLabel="Delete Document"
        pending={deleteMut.isPending}
        onConfirm={() => deleteTargetId && deleteMut.mutate(deleteTargetId)}
        onCancel={() => setDeleteTargetId(null)}
      />
    </div>
  );
}
