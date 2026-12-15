import { useState } from 'react';
import { Check, Copy } from 'lucide-react';

export function CopyButton({
  text,
  label = 'Copy',
  className = 'secondary',
}: {
  text: string;
  label?: string;
  className?: string;
}) {
  const [copied, setCopied] = useState(false);
  const [failed, setFailed] = useState(false);

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(text);
      setCopied(true);
      setFailed(false);
      globalThis.setTimeout(() => setCopied(false), 2000);
    } catch {
      setFailed(true);
    }
  };

  return (
    <button type="button" onClick={() => void handleCopy()} className={className}>
      {copied ? <Check className="h-3.5 w-3.5 text-emerald-400" aria-hidden="true" /> : <Copy className="h-3.5 w-3.5" aria-hidden="true" />}
      <span>{copied ? 'Copied' : failed ? 'Copy failed' : label}</span>
    </button>
  );
}

export function CodeBlock({
  code,
  language,
  caption,
}: {
  code: string;
  language?: string;
  caption?: string;
}) {
  return (
    <div className="rounded-lg border border-border bg-canvas overflow-hidden">
      {(caption || language) && (
        <div className="flex items-center justify-between border-b border-border bg-elevated/60 px-3 py-1.5 text-[11px] text-muted">
          <span className="font-mono uppercase">{language || 'snippet'}</span>
          <div className="flex items-center gap-2">
            {caption && <span>{caption}</span>}
            <CopyButton text={code} className="inline-flex items-center gap-1 rounded px-2 py-0.5 text-[11px] border border-border bg-surface text-fg hover:bg-elevated" />
          </div>
        </div>
      )}
      <pre className="p-3 overflow-x-auto font-mono text-xs leading-relaxed text-fg">{code}</pre>
    </div>
  );
}
