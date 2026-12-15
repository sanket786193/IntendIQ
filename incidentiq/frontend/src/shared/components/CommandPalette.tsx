import { useEffect, useId, useMemo, useRef, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import {
  Command,
  CornerDownLeft,
  FolderGit2,
  Moon,
  Search,
  Sun,
  X,
} from 'lucide-react';
import { clsx } from 'clsx';
import { buildProjectPath } from '@/shared/hooks/useProjectPath';

export interface CommandPaletteRoute {
  id: string;
  label: string;
  group: string;
  to: string;
  keywords?: string;
}

export interface CommandPaletteProject {
  id: string;
  name: string;
  slug?: string;
}

export function CommandPalette({
  open,
  onClose,
  routes,
  projects,
  activeProjectId,
  onSwitchProject,
  resolvedScheme,
  onToggleTheme,
}: {
  open: boolean;
  onClose: () => void;
  routes: CommandPaletteRoute[];
  projects: CommandPaletteProject[];
  activeProjectId: string | null;
  onSwitchProject: (projectId: string) => void;
  resolvedScheme: 'light' | 'dark';
  onToggleTheme: () => void;
}) {
  const navigate = useNavigate();
  const dialogRef = useRef<HTMLDialogElement | null>(null);
  const inputRef = useRef<HTMLInputElement | null>(null);
  const titleId = useId();
  const [query, setQuery] = useState('');
  const [activeIndex, setActiveIndex] = useState(0);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    if (open) {
      setQuery('');
      setActiveIndex(0);
      if (!dialog.open && typeof dialog.showModal === 'function') {
        dialog.showModal();
      }
      globalThis.setTimeout(() => inputRef.current?.focus(), 0);
    } else if (dialog.open) {
      dialog.close();
    }
  }, [open]);

  const items = useMemo(() => {
    const q = query.trim().toLowerCase();
    const list: Array<{
      id: string;
      title: string;
      subtitle: string;
      group: string;
      kind: 'route' | 'search-incidents' | 'search-logs' | 'project' | 'theme';
      run: () => void;
    }> = [];

    for (const r of routes) {
      const hay = `${r.label} ${r.group} ${r.keywords ?? ''}`.toLowerCase();
      if (!q || hay.includes(q)) {
        list.push({
          id: `route-${r.id}`,
          title: r.label,
          subtitle: r.group,
          group: 'Navigation',
          kind: 'route',
          run: () => navigate(r.to),
        });
      }
    }

    for (const p of projects) {
      const hay = `${p.name} ${p.slug ?? ''} project switch`.toLowerCase();
      if (!q || hay.includes(q)) {
        list.push({
          id: `project-${p.id}`,
          title: `Switch to ${p.name}`,
          subtitle: p.id === activeProjectId ? `Active • ${p.slug || p.id}` : p.slug || 'Workspace',
          group: 'Projects',
          kind: 'project',
          run: () => onSwitchProject(p.id),
        });
      }
    }

    const themeHay = 'theme dark light appearance toggle mode';
    if (!q || themeHay.includes(q)) {
      list.push({
        id: 'toggle-theme',
        title: `Switch to ${resolvedScheme === 'dark' ? 'Light' : 'Dark'} Theme`,
        subtitle: 'Preferences',
        group: 'Actions',
        kind: 'theme',
        run: onToggleTheme,
      });
    }

    if (q && activeProjectId) {
      list.push({
        id: 'search-incidents',
        title: `Search incidents for "${query.trim()}"`,
        subtitle: 'Incidents • Keyword filter',
        group: 'Quick Search',
        kind: 'search-incidents',
        run: () => navigate(`${buildProjectPath(activeProjectId, 'incidents')}?keyword=${encodeURIComponent(query.trim())}`),
      });
      list.push({
        id: 'search-logs',
        title: `Search application logs for "${query.trim()}"`,
        subtitle: 'Log Explorer • Message filter',
        group: 'Quick Search',
        kind: 'search-logs',
        run: () => navigate(`${buildProjectPath(activeProjectId, 'logs')}?keyword=${encodeURIComponent(query.trim())}`),
      });
    }

    return list;
  }, [query, activeProjectId, routes, projects, resolvedScheme, navigate, onSwitchProject, onToggleTheme]);

  useEffect(() => {
    setActiveIndex(0);
  }, [query]);

  const executeItem = (idx: number) => {
    const item = items[idx];
    if (!item) return;
    item.run();
    onClose();
  };

  if (!open) return null;

  return (
    <dialog
      ref={dialogRef}
      aria-labelledby={titleId}
      onCancel={(e) => {
        e.preventDefault();
        onClose();
      }}
      onClick={(e) => {
        if (e.target === dialogRef.current) onClose();
      }}
      className="mt-[12vh] mx-auto w-[min(100%-2rem,36rem)] rounded-lg border border-border bg-surface p-0 text-fg shadow-2xl overflow-hidden"
    >
      <h2 id={titleId} className="sr-only">
        Command Palette
      </h2>

      <div className="flex items-center gap-2.5 border-b border-border px-3.5 py-2.5 bg-sidebar">
        <Search className="h-4 w-4 text-muted shrink-0" aria-hidden="true" />
        <input
          ref={inputRef}
          type="text"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === 'ArrowDown') {
              e.preventDefault();
              setActiveIndex((i) => (items.length ? (i + 1) % items.length : 0));
            } else if (e.key === 'ArrowUp') {
              e.preventDefault();
              setActiveIndex((i) => (items.length ? (i - 1 + items.length) % items.length : 0));
            } else if (e.key === 'Enter' && items.length > 0) {
              e.preventDefault();
              executeItem(activeIndex);
            }
          }}
          placeholder="Jump to view, switch project, or search incidents/logs..."
          aria-label="Command search"
          className="w-full bg-transparent text-sm text-fg placeholder:text-muted focus:outline-none"
        />
        <button
          type="button"
          onClick={onClose}
          aria-label="Close command palette"
          className="rounded border border-border bg-elevated p-1 text-muted hover:text-fg"
        >
          <X className="h-3.5 w-3.5" aria-hidden="true" />
        </button>
      </div>

      <div className="max-h-80 overflow-y-auto p-1.5" role="listbox" aria-label="Command options">
        {items.length === 0 ? (
          <p className="py-8 text-center text-xs text-muted">No matching routes or actions.</p>
        ) : (
          items.map((item, idx) => (
            <button
              key={item.id}
              type="button"
              role="option"
              aria-selected={idx === activeIndex}
              onMouseEnter={() => setActiveIndex(idx)}
              onClick={() => executeItem(idx)}
              className={clsx(
                'w-full flex items-center justify-between gap-3 rounded-md px-3 py-2 text-left text-xs transition-colors duration-150',
                idx === activeIndex ? 'bg-accent text-fg' : 'text-muted hover:bg-elevated hover:text-fg',
              )}
            >
              <span className="flex items-center gap-2.5 min-w-0">
                {item.kind === 'project' ? (
                  <FolderGit2 className="h-3.5 w-3.5 shrink-0 text-muted" aria-hidden="true" />
                ) : item.kind === 'theme' ? (
                  resolvedScheme === 'dark' ? (
                    <Sun className="h-3.5 w-3.5 shrink-0 text-muted" aria-hidden="true" />
                  ) : (
                    <Moon className="h-3.5 w-3.5 shrink-0 text-muted" aria-hidden="true" />
                  )
                ) : (
                  <Command className="h-3.5 w-3.5 shrink-0 text-muted" aria-hidden="true" />
                )}
                <span className="font-medium text-fg truncate">{item.title}</span>
              </span>
              <span className="flex items-center gap-2 shrink-0 text-[11px] font-mono text-muted">
                <span>{item.subtitle}</span>
                {idx === activeIndex && <CornerDownLeft className="h-3 w-3 text-fg" aria-hidden="true" />}
              </span>
            </button>
          ))
        )}
      </div>

      <div className="flex items-center justify-between border-t border-border bg-sidebar px-3.5 py-2 text-[11px] text-muted font-mono">
        <span>Arrows to navigate &bull; Enter to open</span>
        <span>ESC to close</span>
      </div>
    </dialog>
  );
}
