import { useState } from 'react';
import { Link, NavLink, Outlet } from 'react-router-dom';
import { ExternalLink, Menu, Moon, Play, Sun, X } from 'lucide-react';
import { clsx } from 'clsx';
import { useAuth } from '@/context/AuthContext';
import { useTheme } from '@/context/ThemeContext';
import { BrandMark } from '@/shared/components/BrandMark';

export const GITHUB_REPO_URL = 'https://github.com/sanket786193/IntendIQ';

export function PublicShell({ children }: { children?: React.ReactNode }) {
  const { isAuthenticated } = useAuth();
  const { resolvedScheme, toggleQuick } = useTheme();
  const [menuOpen, setMenuOpen] = useState(false);

  const navLinkClass = ({ isActive }: { isActive: boolean }) =>
    clsx(
      'text-xs font-medium transition-colors px-2 py-1 rounded',
      isActive ? 'text-fg bg-elevated' : 'text-muted hover:text-fg',
    );

  return (
    <div className="min-h-screen flex flex-col bg-canvas text-fg">
      <header className="sticky top-0 z-30 border-b border-border bg-sidebar/95 backdrop-blur-sm">
        <div className="mx-auto max-w-7xl px-4 sm:px-6 h-14 flex items-center justify-between gap-3">
          <div className="flex items-center gap-6 min-w-0">
            <Link to="/" className="shrink-0" aria-label="IncidentIQ Home">
              <BrandMark subtitle="SRE Control Plane" />
            </Link>

            <nav className="hidden md:flex items-center gap-2" aria-label="Public navigation">
              <a href="/#features" className="text-xs font-medium text-muted hover:text-fg px-2 py-1">
                Features
              </a>
              <a href="/#how-it-works" className="text-xs font-medium text-muted hover:text-fg px-2 py-1">
                How It Works
              </a>
              <Link to="/docs/architecture" className="text-xs font-medium text-muted hover:text-fg px-2 py-1">
                Architecture
              </Link>
              <NavLink to="/docs" className={navLinkClass}>
                Documentation
              </NavLink>
              <NavLink to="/demo" className={navLinkClass}>
                View Demo
              </NavLink>
              <a
                href={GITHUB_REPO_URL}
                target="_blank"
                rel="noreferrer"
                className="inline-flex items-center gap-1 text-xs font-medium text-muted hover:text-fg px-2 py-1"
              >
                <span>GitHub</span>
                <ExternalLink className="h-3 w-3" aria-hidden="true" />
              </a>
            </nav>
          </div>

          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={toggleQuick}
              className="secondary h-8 w-8 p-0"
              aria-label={`Switch theme (current: ${resolvedScheme})`}
              title="Toggle light/dark theme"
            >
              {resolvedScheme === 'dark' ? (
                <Sun className="h-3.5 w-3.5" aria-hidden="true" />
              ) : (
                <Moon className="h-3.5 w-3.5" aria-hidden="true" />
              )}
            </button>

            <div className="hidden sm:flex items-center gap-2">
              {isAuthenticated ? (
                <Link to="/dashboard" className="primary">
                  Open Console
                </Link>
              ) : (
                <>
                  <Link to="/login" className="secondary">
                    Sign In
                  </Link>
                  <Link to="/demo" className="secondary">
                    <Play className="h-3 w-3" aria-hidden="true" />
                    <span>Explore Demo</span>
                  </Link>
                  <Link to="/register" className="primary">
                    Get Started
                  </Link>
                </>
              )}
            </div>

            <button
              type="button"
              className="md:hidden secondary h-8 w-8 p-0"
              aria-label={menuOpen ? 'Close navigation menu' : 'Open navigation menu'}
              aria-expanded={menuOpen}
              onClick={() => setMenuOpen((v) => !v)}
            >
              {menuOpen ? <X className="h-4 w-4" /> : <Menu className="h-4 w-4" />}
            </button>
          </div>
        </div>

        {menuOpen && (
          <nav
            aria-label="Mobile public navigation"
            className="md:hidden border-t border-border bg-sidebar px-4 py-3 space-y-2 text-xs"
          >
            <div className="grid grid-cols-2 gap-2">
              <a href="/#features" onClick={() => setMenuOpen(false)} className="rounded px-2 py-1.5 text-muted hover:bg-elevated hover:text-fg">
                Features
              </a>
              <a href="/#how-it-works" onClick={() => setMenuOpen(false)} className="rounded px-2 py-1.5 text-muted hover:bg-elevated hover:text-fg">
                How It Works
              </a>
              <Link to="/docs/architecture" onClick={() => setMenuOpen(false)} className="rounded px-2 py-1.5 text-muted hover:bg-elevated hover:text-fg">
                Architecture
              </Link>
              <Link to="/docs" onClick={() => setMenuOpen(false)} className="rounded px-2 py-1.5 text-muted hover:bg-elevated hover:text-fg">
                Documentation
              </Link>
              <Link to="/demo" onClick={() => setMenuOpen(false)} className="rounded px-2 py-1.5 text-muted hover:bg-elevated hover:text-fg">
                View Demo
              </Link>
              <a
                href={GITHUB_REPO_URL}
                target="_blank"
                rel="noreferrer"
                className="rounded px-2 py-1.5 text-muted hover:bg-elevated hover:text-fg"
              >
                GitHub Source
              </a>
            </div>
            <div className="flex flex-wrap gap-2 pt-2 border-t border-border">
              {isAuthenticated ? (
                <Link to="/dashboard" onClick={() => setMenuOpen(false)} className="primary flex-1 justify-center">
                  Open Console
                </Link>
              ) : (
                <>
                  <Link to="/login" onClick={() => setMenuOpen(false)} className="secondary flex-1 justify-center">
                    Sign In
                  </Link>
                  <Link to="/register" onClick={() => setMenuOpen(false)} className="primary flex-1 justify-center">
                    Get Started
                  </Link>
                </>
              )}
            </div>
          </nav>
        )}
      </header>

      <main className="flex-1">{children ?? <Outlet />}</main>

      <footer className="border-t border-border bg-sidebar text-xs text-muted">
        <div className="mx-auto max-w-7xl px-4 sm:px-6 py-8 grid grid-cols-1 md:grid-cols-3 gap-6">
          <div className="space-y-2">
            <BrandMark subtitle="v1.0.0-rc1 &bull; Personal Portfolio Platform" />
            <p className="text-[11px] leading-relaxed max-w-sm">
              Open-source Java 21 / Spring Boot / Kafka / PostgreSQL pgvector / React production incident
              management platform. Built for reproducible local engineering evaluation and portfolio study.
            </p>
          </div>

          <div className="grid grid-cols-2 gap-4">
            <div className="space-y-1.5">
              <p className="font-semibold text-fg">Platform</p>
              <ul className="space-y-1">
                <li><Link to="/demo" className="hover:text-fg">Interactive Demo</Link></li>
                <li><Link to="/docs" className="hover:text-fg">Developer Docs</Link></li>
                <li><Link to="/docs/architecture" className="hover:text-fg">Architecture</Link></li>
                <li><Link to="/docs/api" className="hover:text-fg">OpenAPI Reference</Link></li>
              </ul>
            </div>
            <div className="space-y-1.5">
              <p className="font-semibold text-fg">Resources</p>
              <ul className="space-y-1">
                <li>
                  <a href={GITHUB_REPO_URL} target="_blank" rel="noreferrer" className="hover:text-fg">
                    GitHub Repository
                  </a>
                </li>
                <li><Link to="/docs/getting-started" className="hover:text-fg">Local Deployment</Link></li>
                <li><Link to="/login" className="hover:text-fg">Sign In</Link></li>
                <li><Link to="/register" className="hover:text-fg">Register Account</Link></li>
              </ul>
            </div>
          </div>

          <div className="space-y-1.5 md:text-right">
            <p className="font-semibold text-fg">Release &amp; License Notice</p>
            <p className="font-mono text-[11px]">Release v1.0.0-rc1 &bull; Portfolio Release Candidate</p>
            <p className="text-[11px] leading-relaxed">
              Portfolio &amp; engineering demonstration software. Not affiliated with commercial SaaS
              vendors; interactive demo telemetry uses strictly synthetic data.
            </p>
          </div>
        </div>
      </footer>
    </div>
  );
}
