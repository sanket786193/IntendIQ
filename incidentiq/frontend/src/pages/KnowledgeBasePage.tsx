import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { BookPlus, CheckCircle2, RefreshCw, Search, Trash2, Upload } from 'lucide-react';
import { useProject } from '@/context/ProjectContext';
import { knowledgeApi } from '@/lib/endpoints';
import { Card, StatusBadge, formatDateTime } from '@/components/ui/Badges';
import { EmptyPanel, ErrorPanel, LoadingPanel } from '@/components/ui/DataState';
import { ApiError } from '@/lib/apiClient';

export function KnowledgeBasePage() {
  const { activeProjectId, activeProject } = useProject();
  const queryClient = useQueryClient();
  const canManage = activeProject?.currentUserRole !== 'VIEWER';
  const isMaintainer = activeProject?.currentUserRole === 'OWNER' || activeProject?.currentUserRole === 'MAINTAINER';

  const [title, setTitle] = useState('');
  const [docType, setDocType] = useState('RUNBOOK');
  const [content, setContent] = useState('');
  const [searchQuery, setSearchQuery] = useState('');
  const [searchStrategy, setSearchStrategy] = useState<'HYBRID' | 'SEMANTIC' | 'KEYWORD'>('HYBRID');
  const [error, setError] = useState<string | null>(null);

  const docsQuery = useQuery({
    queryKey: ['knowledge', activeProjectId, 'docs'],
    queryFn: () => knowledgeApi.listDocuments(activeProjectId!),
    enabled: Boolean(activeProjectId),
  });

  const statsQuery = useQuery({
    queryKey: ['knowledge', activeProjectId, 'stats'],
    queryFn: () => knowledgeApi.statistics(activeProjectId!),
    enabled: Boolean(activeProjectId),
  });

  const createTextMut = useMutation({
    mutationFn: () =>
      knowledgeApi.createTextDocument(activeProjectId!, {
        title,
        documentType: docType,
        category: 'DATABASE',
        environment: 'PRODUCTION',
        content,
      }),
    onSuccess: () => {
      setTitle('');
      setContent('');
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['knowledge', activeProjectId] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Failed to ingest knowledge document'),
  });

  const uploadMut = useMutation({
    mutationFn: (file: File) => {
      const fd = new FormData();
      fd.append('file', file);
      fd.append('documentType', docType);
      fd.append('category', 'GENERAL');
      return knowledgeApi.uploadFile(activeProjectId!, fd);
    },
    onSuccess: () => {
      setError(null);
      void queryClient.invalidateQueries({ queryKey: ['knowledge', activeProjectId] });
    },
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Upload failed'),
  });

  const searchMut = useMutation({
    mutationFn: () => knowledgeApi.search(activeProjectId!, { query: searchQuery, strategy: searchStrategy, topK: 5 }),
    onError: (err) => setError(err instanceof ApiError ? err.message : 'Search failed'),
  });

  const verifyMut = useMutation({
    mutationFn: (docId: string) => knowledgeApi.verifyDocument(activeProjectId!, docId, 'VERIFIED'),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['knowledge', activeProjectId] }),
  });

  const reindexMut = useMutation({
    mutationFn: (docId: string) => knowledgeApi.reindexDocument(activeProjectId!, docId),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['knowledge', activeProjectId] }),
  });

  const deleteMut = useMutation({
    mutationFn: (docId: string) => knowledgeApi.deleteDocument(activeProjectId!, docId),
    onSuccess: () => void queryClient.invalidateQueries({ queryKey: ['knowledge', activeProjectId] }),
  });

  if (!activeProjectId) return <EmptyPanel title="No project selected" description="Select a project first." />;

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2">
        <div>
          <h1 className="text-xl font-bold tracking-tight">Knowledge Base & Hybrid RAG</h1>
          <p className="text-xs text-muted">Runbooks, postmortems & technical docs indexed into pgvector + PostgreSQL TSVECTOR</p>
        </div>
        {statsQuery.data && (
          <div className="flex gap-3 text-xs text-muted tabular-nums">
            <span>Indexed: <strong className="text-fg">{statsQuery.data.indexedDocuments}</strong></span>
            <span>Chunks: <strong className="text-fg">{statsQuery.data.totalActiveChunks}</strong></span>
            <span>Queries: <strong className="text-fg">{statsQuery.data.totalRetrievalQueries}</strong></span>
          </div>
        )}
      </div>

      {error && <ErrorPanel message={error} />}

      {/* Search Sandbox */}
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
              className="w-full rounded border border-border bg-canvas pl-8 pr-3 py-1.5 text-sm"
            />
          </div>
          <select
            aria-label="Retrieval strategy"
            value={searchStrategy}
            onChange={(e) => setSearchStrategy(e.target.value as 'HYBRID' | 'SEMANTIC' | 'KEYWORD')}
            className="rounded border border-border bg-canvas px-3 py-1.5 text-xs font-semibold"
          >
            <option value="HYBRID">HYBRID (RRF)</option>
            <option value="SEMANTIC">SEMANTIC (pgvector)</option>
            <option value="KEYWORD">KEYWORD (TSVECTOR)</option>
          </select>
          <button
            type="submit"
            disabled={searchMut.isPending}
            className="rounded bg-blue-600 hover:bg-blue-500 px-4 py-1.5 text-xs font-semibold text-white"
          >
            {searchMut.isPending ? 'Searching...' : 'Retrieve'}
          </button>
        </form>

        {searchMut.data && (
          <div className="space-y-2 pt-2">
            <p className="text-[11px] text-muted">
              Strategy: <strong>{searchMut.data.strategy}</strong> &bull; Semantic hits: {searchMut.data.semanticHits} &bull; Keyword hits: {searchMut.data.keywordHits} &bull; {searchMut.data.retrievalDurationMs}ms
              {searchMut.data.degraded && ' (degraded to keyword fallback)'}
            </p>
            {searchMut.data.results.length === 0 ? (
              <p className="text-xs text-muted">No matching grounded chunks found.</p>
            ) : (
              searchMut.data.results.map((r) => (
                <div key={r.chunkId} className="rounded border border-border bg-canvas p-3 text-xs space-y-1">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <span className="font-semibold text-blue-400">
                      #{r.rank} {r.title} {r.section ? `(${r.section})` : ''}
                    </span>
                    <div className="flex items-center gap-2">
                      <StatusBadge status={r.verificationStatus} />
                      <span className="font-mono text-[11px] text-muted">
                        {r.matchSource} &bull; {r.score.toFixed(4)}
                      </span>
                    </div>
                  </div>
                  <p className="text-muted whitespace-pre-line">{r.excerpt}</p>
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
            <label className="inline-flex items-center gap-1.5 cursor-pointer rounded border border-border bg-elevated hover:bg-surface px-3 py-1.5 text-xs font-medium">
              <Upload className="h-3.5 w-3.5 text-blue-400" />
              <span>Upload TXT / MD / PDF / DOCX</span>
              <input
                type="file"
                accept=".txt,.md,.pdf,.docx"
                className="hidden"
                onChange={(e) => {
                  const file = e.target.files?.[0];
                  if (file) uploadMut.mutate(file);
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
                className="sm:col-span-2 rounded border border-border bg-canvas px-3 py-1.5 text-sm"
              />
              <select
                aria-label="Document type"
                value={docType}
                onChange={(e) => setDocType(e.target.value)}
                className="rounded border border-border bg-canvas px-3 py-1.5 text-xs"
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
              placeholder="# Symptoms\n...\n# Remediation\n..."
              className="w-full rounded border border-border bg-canvas px-3 py-2 text-xs font-mono"
            />
            <button
              type="submit"
              disabled={createTextMut.isPending}
              className="inline-flex items-center gap-1.5 rounded bg-blue-600 hover:bg-blue-500 px-3 py-1.5 text-xs font-semibold text-white"
            >
              <BookPlus className="h-3.5 w-3.5" /> Save & Queue Embedding
            </button>
          </form>
        </Card>
      )}

      {/* Documents Table */}
      {docsQuery.isLoading ? (
        <LoadingPanel label="Loading knowledge documents..." />
      ) : (docsQuery.data?.content ?? []).length === 0 ? (
        <EmptyPanel title="No knowledge documents yet" description="Add runbooks or resolve incidents to populate RAG knowledge." />
      ) : (
        <Card className="p-0 overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="border-b border-border bg-elevated/60 text-muted uppercase">
                <tr>
                  <th className="px-4 py-3">Title</th>
                  <th className="px-4 py-3">Type</th>
                  <th className="px-4 py-3">Index Status</th>
                  <th className="px-4 py-3">Verification</th>
                  <th className="px-4 py-3">Updated</th>
                  {isMaintainer && <th className="px-4 py-3 text-right">Actions</th>}
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {docsQuery.data!.content.map((d) => (
                  <tr key={d.id}>
                    <td className="px-4 py-3 font-medium">{d.title}</td>
                    <td className="px-4 py-3 font-mono text-[11px] text-muted">{d.documentType}</td>
                    <td className="px-4 py-3"><StatusBadge status={d.status} /></td>
                    <td className="px-4 py-3"><StatusBadge status={d.verificationStatus} /></td>
                    <td className="px-4 py-3 text-muted">{formatDateTime(d.updatedAt)}</td>
                    {isMaintainer && (
                      <td className="px-4 py-3 text-right space-x-1.5 whitespace-nowrap">
                        <button
                          type="button"
                          onClick={() => verifyMut.mutate(d.id)}
                          title="Mark Verified"
                          className="rounded border border-border p-1 hover:text-emerald-400"
                        >
                          <CheckCircle2 className="h-3.5 w-3.5" />
                        </button>
                        <button
                          type="button"
                          onClick={() => reindexMut.mutate(d.id)}
                          title="Reindex"
                          className="rounded border border-border p-1 hover:text-blue-400"
                        >
                          <RefreshCw className="h-3.5 w-3.5" />
                        </button>
                        <button
                          type="button"
                          onClick={() => deleteMut.mutate(d.id)}
                          title="Delete"
                          className="rounded border border-border p-1 hover:text-red-400"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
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
    </div>
  );
}
