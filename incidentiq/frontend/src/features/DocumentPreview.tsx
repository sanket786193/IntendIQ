import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { knowledgeApi } from '@/lib/endpoints';

export function DocumentPreview({ project, id }: { project: string; id: string }) {
  const [open, setOpen] = useState(false);
  const [page, setPage] = useState(0);

  const q = useQuery({
    queryKey: ['knowledge', project, id, 'preview', page],
    enabled: open,
    queryFn: () =>
      Promise.all([
        knowledgeApi.listVersions(project, id),
        knowledgeApi.listChunks(project, id, page, 20),
      ]),
  });

  return (
    <details onToggle={(e) => setOpen(e.currentTarget.open)}>
      <summary className="text-xs font-semibold">Versions and chunks</summary>
      {open &&
        (q.isPending ? (
          <p className="text-xs text-muted p-2">Loading source...</p>
        ) : q.error ? (
          <p role="alert" className="text-xs text-red-400 p-2">
            {(q.error as Error).message}
          </p>
        ) : (
          <div className="max-h-80 overflow-auto max-w-md space-y-2 p-2 text-xs">
            {q.data[0].map((v) => (
              <p key={v.id} className="font-mono text-[11px] text-muted">
                Revision {v.revision} / {v.status} {v.indexedAt}
              </p>
            ))}
            {!q.data[1].content?.length && <p className="text-muted">No indexed chunks available.</p>}
            {q.data[1].content?.map((c) => (
              <article className="p-3 rounded border border-border bg-canvas space-y-1" key={c.id}>
                <h3 className="font-semibold text-fg">
                  {c.sectionHeading || `Chunk ${c.chunkIndex}`}
                </h3>
                <pre className="whitespace-pre-wrap">{c.content}</pre>
              </article>
            ))}
            <div className="flex gap-2 pt-1">
              <button
                type="button"
                className="secondary"
                disabled={!page}
                onClick={() => setPage(page - 1)}
              >
                Previous
              </button>
              <button
                type="button"
                className="secondary"
                disabled={q.data[1].last}
                onClick={() => setPage(page + 1)}
              >
                Next
              </button>
            </div>
          </div>
        ))}
    </details>
  );
}
