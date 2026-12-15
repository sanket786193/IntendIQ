import { useEffect, useId, useRef } from 'react';
import { AlertTriangle, X } from 'lucide-react';

interface ConfirmDialogProps {
  open: boolean;
  title: string;
  description: string;
  confirmLabel?: string;
  cancelLabel?: string;
  variant?: 'danger' | 'primary';
  pending?: boolean;
  onConfirm: () => void;
  onCancel: () => void;
}

export function ConfirmDialog({
  open,
  title,
  description,
  confirmLabel = 'Confirm',
  cancelLabel = 'Cancel',
  variant = 'danger',
  pending = false,
  onConfirm,
  onCancel,
}: ConfirmDialogProps) {
  const ref = useRef<HTMLDialogElement | null>(null);
  const titleId = useId();
  const descId = useId();

  useEffect(() => {
    const dialog = ref.current;
    if (!dialog) return;
    if (open) {
      if (!dialog.open && typeof dialog.showModal === 'function') {
        dialog.showModal();
      }
    } else if (dialog.open) {
      dialog.close();
    }
  }, [open]);

  if (!open) return null;

  return (
    <dialog
      ref={ref}
      aria-labelledby={titleId}
      aria-describedby={descId}
      onCancel={(e) => {
        e.preventDefault();
        if (!pending) onCancel();
      }}
      onClick={(e) => {
        if (e.target === ref.current && !pending) {
          onCancel();
        }
      }}
      className="m-auto w-[min(100%-2rem,28rem)] rounded-xl border border-border bg-surface p-0 text-fg shadow-2xl"
    >
      <div className="p-5 space-y-4">
        <div className="flex items-start justify-between gap-3">
          <div className="flex items-start gap-3">
            {variant === 'danger' && (
              <div className="rounded-lg bg-red-500/15 p-2 text-red-400 shrink-0">
                <AlertTriangle className="h-4 w-4" aria-hidden="true" />
              </div>
            )}
            <div>
              <h2 id={titleId} className="text-sm font-bold text-fg">
                {title}
              </h2>
              <p id={descId} className="mt-1.5 text-xs text-muted leading-relaxed">
                {description}
              </p>
            </div>
          </div>
          <button
            type="button"
            disabled={pending}
            onClick={onCancel}
            aria-label="Close confirmation dialog"
            className="rounded p-1 text-muted hover:text-fg hover:bg-elevated"
          >
            <X className="h-4 w-4" aria-hidden="true" />
          </button>
        </div>
        <div className="flex justify-end gap-2 pt-2 border-t border-border">
          <button type="button" disabled={pending} onClick={onCancel} className="secondary">
            {cancelLabel}
          </button>
          <button
            type="button"
            disabled={pending}
            onClick={onConfirm}
            className={variant === 'danger' ? 'danger' : 'primary'}
          >
            {pending ? 'Working...' : confirmLabel}
          </button>
        </div>
      </div>
    </dialog>
  );
}
