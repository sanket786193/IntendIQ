# Phase 10 Frontend Architecture (`incidentiq/frontend/`)

Historical snapshot. See [current architecture](architecture.md) and the [delivery report](delivery-report.md) for the implementation and verification status.

- **Stack**: React 18, strict TypeScript (`tsconfig.app.json`), Vite 6, Tailwind CSS, TanStack Query v5, React Router v7, React Hook Form + Zod, Recharts, Lucide icons, Vitest + React Testing Library, and Playwright E2E spec.
- **Session & Refresh Client (`src/lib/apiClient.ts`)**: Attaches Bearer JWT + `X-Correlation-Id`, parses RFC 9457 `ProblemDetail`, and coalesces concurrent `401` refreshes through a single-flight lock (`refreshAccessTokenSingleFlight`).
- **Real-Time SSE (`src/lib/sseClient.ts`, `src/hooks/useProjectSse.ts`)**: `fetch` `ReadableStream` SSE client transmitting `Authorization: Bearer` headers and invalidating TanStack Query caches (`incidents`, `analyses`, `knowledge`, `dashboard`, `notifications`) on incoming events.
- **Theme System (`src/context/ThemeContext.tsx`, `index.html`, `src/index.css`)**: Follows `<meta name="color-scheme" content="light dark">` + CSS `:root` cascade with Dark `#0B0F17` technical SRE palette, Light `#F8FAFC` mode, zero-flash inline boot script, and quick + 3-state System/Light/Dark switching.
- **Deployment (`frontend/Dockerfile`, `frontend/nginx.conf`)**: Multi-stage Node 22 build -> Nginx 1.27 SPA + unbuffered `/api/` SSE proxy (`proxy_buffering off`).
