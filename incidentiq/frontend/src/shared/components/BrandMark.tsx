export function BrandMark({ subtitle }: { subtitle?: string }) {
  return (
    <span className="inline-flex items-center gap-2.5 select-none">
      <span
        className="h-8 w-8 rounded-md bg-primary text-primary-fg flex items-center justify-center shrink-0 border border-border"
        aria-hidden="true"
      >
        <svg viewBox="0 0 24 24" className="h-4 w-4" fill="none">
          <path
            d="M3 14h4l2.5-6 3.5 9.5 3-6.5 2 3h3"
            stroke="currentColor"
            strokeWidth="2.2"
            strokeLinecap="round"
            strokeLinejoin="round"
          />
        </svg>
      </span>
      <span className="leading-tight text-left">
        <span className="block text-sm font-bold tracking-tight text-fg">IncidentIQ</span>
        {subtitle && (
          <span className="block text-[10px] font-mono text-muted tracking-tight">{subtitle}</span>
        )}
      </span>
    </span>
  );
}
