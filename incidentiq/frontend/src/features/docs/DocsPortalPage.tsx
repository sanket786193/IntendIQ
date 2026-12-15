import { useState } from 'react';
import { Link, NavLink, useParams } from 'react-router-dom';
import { BookOpen, Code2, Play, Terminal } from 'lucide-react';
import { clsx } from 'clsx';
import { PublicShell } from '@/features/public/PublicShell';
import { DOC_TOPICS, INTEGRATION_SNIPPETS } from '@/features/docs/docsContent';
import { CodeBlock } from '@/shared/components/CodeBlock';
import { useDocumentMeta } from '@/shared/hooks/useDocumentMeta';

const LANGUAGES = ['Java & Spring Boot', 'Go', 'Python', 'Node.js', 'cURL'] as const;

export function DocsPortalPage() {
  const { topic } = useParams<{ topic?: string }>();
  const current = DOC_TOPICS.find((t) => t.slug === topic) ?? DOC_TOPICS[0];

  const [lang, setLang] = useState<(typeof LANGUAGES)[number]>('Java & Spring Boot');
  const [ingestMode, setIngestMode] = useState<'single' | 'batch'>('single');

  useDocumentMeta({
    title: `${current.title} — IncidentIQ Docs`,
    description: current.summary,
    robots: 'index,follow',
  });

  return (
    <PublicShell>
      <div className="mx-auto max-w-7xl px-4 sm:px-6 py-8 grid grid-cols-1 lg:grid-cols-12 gap-6">
        <aside className="lg:col-span-3 space-y-4">
          <div className="rounded-lg border border-border bg-surface p-3.5 space-y-2">
            <div className="flex items-center gap-2 text-xs font-semibold text-fg">
              <BookOpen className="h-4 w-4 text-fg" aria-hidden="true" />
              <span>Developer Documentation</span>
            </div>
            <p className="text-[11px] text-muted leading-relaxed">
              Verified API contracts, SDK ingestion guides, architecture boundaries, and deployment steps.
            </p>
          </div>

          <nav aria-label="Documentation topics" className="rounded-lg border border-border bg-surface p-2 space-y-1">
            {DOC_TOPICS.map((item) => (
              <NavLink
                key={item.slug}
                to={`/docs/${item.slug}`}
                className={({ isActive }) =>
                  clsx(
                    'flex items-center justify-between rounded-md px-3 py-2 text-xs transition-colors',
                    isActive || current.slug === item.slug
                      ? 'bg-accent text-fg font-semibold border border-border'
                      : 'text-muted hover:text-fg hover:bg-elevated border border-transparent',
                  )
                }
              >
                <span className="truncate">{item.title}</span>
              </NavLink>
            ))}
          </nav>

          <div className="rounded-lg border border-border bg-surface p-3.5 space-y-2 text-xs">
            <p className="font-semibold text-fg">Try Without Setup</p>
            <p className="text-[11px] text-muted">
              Simulate detection rules and inspect Commerce Platform workflows safely in the browser sandbox.
            </p>
            <Link to="/demo" className="primary w-full justify-center">
              <Play className="h-3.5 w-3.5" aria-hidden="true" />
              <span>Open Demo Environment</span>
            </Link>
          </div>
        </aside>

        <article className="lg:col-span-9 space-y-6 min-w-0">
          <header className="rounded-xl border border-border bg-surface p-5 space-y-2">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span className="rounded border border-border bg-elevated px-2 py-0.5 font-mono text-[10px] uppercase tracking-wider text-fg">
                {current.badge}
              </span>
              <span className="font-mono text-[11px] text-muted">/docs/{current.slug}</span>
            </div>
            <h1 className="text-xl sm:text-2xl font-bold tracking-tight text-fg">{current.title}</h1>
            <p className="text-xs sm:text-sm text-muted">{current.summary}</p>
          </header>

          {current.sections.map((section) => (
            <section key={section.heading} className="rounded-xl border border-border bg-surface p-5 space-y-3">
              <h2 className="text-base font-semibold text-fg">{section.heading}</h2>
              {section.body.map((paragraph, idx) => (
                <p key={idx} className="text-xs sm:text-sm text-muted leading-relaxed">
                  {paragraph}
                </p>
              ))}
              {section.bullets && (
                <ul className="space-y-1.5 text-xs text-fg pt-1">
                  {section.bullets.map((bullet, idx) => (
                    <li key={idx} className="flex items-start gap-2">
                      <span className="mt-1.5 h-1.5 w-1.5 rounded-full bg-muted shrink-0" aria-hidden="true" />
                      <span className="leading-relaxed">{bullet}</span>
                    </li>
                  ))}
                </ul>
              )}
              {section.code && (
                <div className="pt-1">
                  <CodeBlock
                    code={section.code.snippet}
                    language={section.code.language}
                    caption={section.code.caption}
                  />
                </div>
              )}
            </section>
          ))}

          {(current.slug === 'log-ingestion' || current.slug === 'getting-started') && (
            <section className="rounded-xl border border-border bg-surface p-5 space-y-4">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div className="flex items-center gap-2">
                  <Terminal className="h-4 w-4 text-fg" aria-hidden="true" />
                  <h2 className="text-base font-semibold text-fg">
                    Application Integration Examples (Env-Var Credentials)
                  </h2>
                </div>
                <div className="inline-flex rounded-md border border-border bg-canvas p-0.5 text-xs">
                  <button
                    type="button"
                    onClick={() => setIngestMode('single')}
                    className={clsx(
                      'rounded px-2.5 py-1 font-medium transition-colors duration-150',
                      ingestMode === 'single' ? 'bg-primary text-primary-fg' : 'text-muted hover:text-fg',
                    )}
                  >
                    Single (/logs/ingest)
                  </button>
                  <button
                    type="button"
                    onClick={() => setIngestMode('batch')}
                    className={clsx(
                      'rounded px-2.5 py-1 font-medium transition-colors duration-150',
                      ingestMode === 'batch' ? 'bg-primary text-primary-fg' : 'text-muted hover:text-fg',
                    )}
                  >
                    Batch (/logs/ingest/batch)
                  </button>
                </div>
              </div>

              <p className="text-xs text-muted">
                Supply your one-time generated service credential via environment variable{' '}
                <code className="font-mono text-fg">INCIDENTIQ_INGEST_KEY</code> in{' '}
                <code className="font-mono text-fg">X-IncidentIQ-API-Key</code>. Never commit plaintext keys in
                source repositories or frontend bundles.
              </p>

              <div className="flex flex-wrap gap-1.5" role="tablist" aria-label="SDK Languages">
                {LANGUAGES.map((item) => (
                  <button
                    key={item}
                    type="button"
                    role="tab"
                    aria-selected={lang === item}
                    onClick={() => setLang(item)}
                    className={clsx(
                      'inline-flex items-center gap-1.5 rounded-md px-3 py-1.5 text-xs font-medium transition-colors duration-150',
                      lang === item ? 'bg-primary text-primary-fg' : 'border border-border bg-canvas text-muted hover:text-fg',
                    )}
                  >
                    <Code2 className="h-3.5 w-3.5" aria-hidden="true" />
                    <span>{item}</span>
                  </button>
                ))}
              </div>

              <CodeBlock
                code={INTEGRATION_SNIPPETS[lang][ingestMode]}
                language={lang}
                caption={`Endpoint: POST /api/v1/logs/ingest${ingestMode === 'batch' ? '/batch' : ''} • Header: X-IncidentIQ-API-Key`}
              />
            </section>
          )}
        </article>
      </div>
    </PublicShell>
  );
}
