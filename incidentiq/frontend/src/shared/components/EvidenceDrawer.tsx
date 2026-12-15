import { useEffect, useId, useRef } from 'react';
import { FileSearch, X } from 'lucide-react';
import type { AnalysisEvidence } from '@/types/api';
import { formatDateTime } from '@/shared/utils/format';

export function EvidenceDrawer({
  evidenceId,
  evidence,
  onClose,
}: {
  evidenceId: string | null;
  evidence: AnalysisEvidence[];
  onClose: () => void;
}) {
  const ref = useRef<HTMLDialogElement | null>(null);
  const titleId = useId();
  const match = evidenceId ? evidence.find((e) => e.evidenceId === evidenceId) : undefined;

  useEffect(() => {
    const dialog = ref.current;
    if (!dialog) return;
    if (evidenceId) {
      if (!dialog.open && typeof dialog.showModal === 'function') {
        dialog.showModal();
      }
    } else if (dialog.open) {
      dialog.close();
    }
  }, [evidenceId]);

  if (!evidenceId) return null;

  return (
    <dialog
      ref={ref}
      aria-labelledby={titleId}
      onCancel={(e) => {
        e.preventDefault();
        onClose();
      }}
      onClick={(e) => {
        if (e.target === ref.current) onClose();
      }}
      className="ml-auto my-0 mr-0 h-screen max-h-screen w-[min(100vw,32rem)] border-l border-border bg-surface p-0 text-fg shadow-2xl"
    >
      <div className="flex h-full flex-col">
        <div className="flex items-center justify-between border-b border-border px-5 py-4">
          <div className="flex items-center gap-2">
            <FileSearch className="h-4 w-4 text-fg" aria-hidden="true" />
            <h2 id={titleId} className="text-sm font-bold text-fg">
              Evidence Citation <span className="font-mono text-fg">{evidenceId}</span>
            </h2>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close evidence drawer"
            className="rounded p-1 text-muted hover:text-fg hover:bg-elevated"
          >
            <X className="h-4 w-4" aria-hidden="true" />
          </button>
        </div>

        <div className="flex-1 overflow-y-auto p-5 space-y-4 text-xs">
          {!match ? (
            <div className="rounded-lg border border-amber-500/40 bg-amber-500/10 p-4 text-amber-200">
              Source unavailable in this analysis snapshot.
            </div>
          ) : (
            <>
              <dl className="grid grid-cols-1 gap-2 rounded-lg border border-border bg-canvas p-3">
                <div className="flex justify-between gap-2">
                  <dt className="text-muted">Evidence Type</dt>
                  <dd className="font-mono font-semibold text-fg">{match.type}</dd>
                </div>
                <div className="flex justify-between gap-2">
                  <dt className="text-muted">Source Resource ID</dt>
                  <dd className="font-mono text-fg break-all">{match.sourceId}</dd>
                </div>
                {match.timestamp && (
                  <div className="flex justify-between gap-2">
                    <dt className="text-muted">Observed Timestamp</dt>
                    <dd className="tabular-nums text-fg">{formatDateTime(match.timestamp)}</dd>
                  </div>
                )}
              </dl>

              <div>
                <p className="font-semibold text-muted uppercase tracking-wider text-[11px] mb-1.5">
                  Sanitized Evidence Excerpt
                </p>
                <pre className="rounded-lg border border-border bg-canvas p-3 font-mono text-xs leading-relaxed text-fg whitespace-pre-wrap">
                  {match.summary}
                </pre>
              </div>
            </>
          )}
        </div>
      </div>
    </dialog>
  );
}
