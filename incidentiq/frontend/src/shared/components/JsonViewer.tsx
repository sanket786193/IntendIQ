import { CopyButton } from './CodeBlock';

export function JsonViewer({
  data,
  title,
}: {
  data: unknown;
  title?: string;
}) {
  let formatted = '';
  try {
    formatted = typeof data === 'string' ? data : JSON.stringify(data, null, 2);
  } catch {
    formatted = String(data);
  }

  return (
    <div className="rounded-md border border-border bg-canvas overflow-hidden">
      <div className="flex items-center justify-between border-b border-border bg-elevated/50 px-3 py-1.5 text-[11px] text-muted">
        <span className="font-mono font-semibold">{title || 'JSON'}</span>
        <CopyButton
          text={formatted}
          label="Copy JSON"
          className="inline-flex items-center gap-1 rounded border border-border bg-surface px-2 py-0.5 text-[11px] text-fg hover:bg-elevated"
        />
      </div>
      <pre className="max-h-72 overflow-auto p-3 font-mono text-[11px] leading-relaxed text-fg">
        {formatted}
      </pre>
    </div>
  );
}
