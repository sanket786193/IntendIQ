import React, { createContext, useContext, useEffect, useState } from 'react';

export type ColorSchemePreference = 'system' | 'light' | 'dark';

interface ThemeContextValue {
  scheme: ColorSchemePreference;
  resolvedScheme: 'light' | 'dark';
  setScheme: (next: ColorSchemePreference) => void;
  toggleQuick: () => void;
}

const ThemeContext = createContext<ThemeContextValue | undefined>(undefined);

function getSystemScheme(): 'light' | 'dark' {
  if (typeof window === 'undefined' || !window.matchMedia) {
    return 'dark';
  }
  return window.matchMedia('(prefers-color-scheme: light)').matches ? 'light' : 'dark';
}

function readStoredScheme(): ColorSchemePreference {
  try {
    const val = localStorage.getItem('color-scheme');
    if (val === 'system') return val;
    if (val === 'light' || val === 'dark') return val;
  } catch {
    // ignore
  }
  return 'dark';
}

function applyMetaColorScheme(scheme: ColorSchemePreference) {
  const meta = document.querySelector<HTMLMetaElement>('meta[name="color-scheme"]');
  if (meta) {
    meta.content = scheme === 'system' ? 'light dark' : scheme;
  }
}

export function ThemeProvider({ children }: { children: React.ReactNode }) {
  const [scheme, setSchemeState] = useState<ColorSchemePreference>(() => readStoredScheme());
  const [systemScheme, setSystemScheme] = useState<'light' | 'dark'>(() => getSystemScheme());

  const resolvedScheme = scheme === 'system' ? systemScheme : scheme;

  const setScheme = (next: ColorSchemePreference) => {
    setSchemeState(next);
    applyMetaColorScheme(next);
    try {
      if (next === 'system') {
        localStorage.setItem('color-scheme', 'system');
      } else {
        localStorage.setItem('color-scheme', next);
      }
    } catch {
      // ignore
    }
  };

  const toggleQuick = () => {
    const target = resolvedScheme === 'dark' ? 'light' : 'dark';
    setScheme(target);
  };

  useEffect(() => {
    applyMetaColorScheme(scheme);
  }, [scheme]);

  useEffect(() => {
    if (!window.matchMedia) return;
    const mq = window.matchMedia('(prefers-color-scheme: light)');
    const onMedia = () => setSystemScheme(mq.matches ? 'light' : 'dark');
    mq.addEventListener('change', onMedia);
    const onStorage = (e: StorageEvent) => {
      if (e.key === 'color-scheme') {
        setSchemeState(readStoredScheme());
      }
    };
    window.addEventListener('storage', onStorage);
    return () => {
      mq.removeEventListener('change', onMedia);
      window.removeEventListener('storage', onStorage);
    };
  }, []);

  return (
    <ThemeContext.Provider value={{ scheme, resolvedScheme, setScheme, toggleQuick }}>
      {children}
    </ThemeContext.Provider>
  );
}

export function useTheme() {
  const ctx = useContext(ThemeContext);
  if (!ctx) throw new Error('useTheme must be used inside ThemeProvider');
  return ctx;
}
