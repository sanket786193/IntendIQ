import { useState } from 'react';
import { Link } from 'react-router-dom';
import { HelpCircle, X } from 'lucide-react';

export function FeatureDiscoveryBanner({
  storageKey,
  title,
  summary,
  docHref,
  docLabel = 'Read guide',
}: {
  storageKey: string;
  title: string;
  summary: string;
  docHref: string;
  docLabel?: string;
}) {
  const [dismissed, setDismissed] = useState(() => {
    try {
      return localStorage.getItem(`iiq_tip_${storageKey}`) === '1';
    } catch {
      return false;
    }
  });

  if (dismissed) return null;

  return (
    <aside
      aria-label={title}
      className="rounded-lg border border-border bg-surface px-3.5 py-2.5 flex flex-wrap items-center justify-between gap-3 text-xs"
    >
      <div className="flex items-start gap-2.5 min-w-0 flex-1">
        <HelpCircle className="h-4 w-4 text-fg shrink-0 mt-0.5" aria-hidden="true" />
        <p className="text-muted leading-relaxed">
          <strong className="text-fg">{title}:</strong> {summary}{' '}
          <Link to={docHref} className="text-fg underline underline-offset-2 hover:opacity-80 font-medium">
            {docLabel}
          </Link>
        </p>
      </div>
      <button
        type="button"
        onClick={() => {
          setDismissed(true);
          try {
            localStorage.setItem(`iiq_tip_${storageKey}`, '1');
          } catch {
            // ignore storage restricted frames
          }
        }}
        className="secondary h-7 w-7 p-0 shrink-0"
        aria-label={`Dismiss ${title} tip`}
      >
        <X className="h-3.5 w-3.5" />
      </button>
    </aside>
  );
}
