# Frontend Performance Report

## Production Build Bundle Breakdown (`vite build`, 2026-12-15)

`npm run build` (`tsc --noEmit -p tsconfig.app.json && vite build`) transformed `2113` modules cleanly in `12.09s` with route-level `React.lazy` splitting and `manualChunks` vendor separation:

| Asset / Chunk | Raw Size | Gzip Size | Notes |
|---|---:|---:|---|
| `dist/index.html` | `0.88 kB` | `0.43 kB` | SPA entry HTML |
| `dist/assets/index-BFAEipZr.css` | `29.83 kB` | `6.48 kB` | Tailwind CSS + dark/light tokens |
| `dist/assets/index-NIFStjh1.js` | `66.61 kB` | `17.80 kB` | Entry router + shell + shared clients |
| `dist/assets/react-vendor-A4pfKhZv.js` | `182.53 kB` | `60.20 kB` | `react`, `react-dom`, `react-router-dom` |
| `dist/assets/query-vendor-CVQS5twE.js` | `42.20 kB` | `12.72 kB` | `@tanstack/react-query` (`staleTime: 15s`) |
| `dist/assets/forms-vendor-Don1nvay.js` | `119.50 kB` | `31.92 kB` | `react-hook-form`, `@hookform/resolvers`, `zod`, `lucide-react` |
| `dist/assets/charts-vendor-Bunx_-32.js` | `407.28 kB` | `111.43 kB` | Lazy-loaded `recharts` chunk (only fetched on Overview & Analytics) |
| `dist/assets/ProjectsDirectoryPage-B_4uipO3.js` | `57.67 kB` | `16.00 kB` | Includes `@tanstack/react-table` |
| `dist/assets/IncidentDetailPage-DDZjcG-1.js` | `15.32 kB` | `4.41 kB` | Lazy incident triage route |
| `dist/assets/DashboardOverviewPage-COv2NMRp.js` | `12.35 kB` | `3.88 kB` | Lazy operational overview route |
| `dist/assets/LogExplorerPage-CLX33hu2.js` | `10.35 kB` | `3.09 kB` | Lazy cursor-paginated log explorer |

## Runtime Optimizations & Measurement Boundaries

- **Keyset Cursor Pagination & Request Abort**: `LogExplorerPage` debounces keyword/trace/correlation filters (`300ms` via `useDebouncedValue`), passes `AbortSignal` to `fetch`, and caps cursor pages at `50` records without retaining unbounded client arrays.
- **SSE Event Deduplication**: `useProjectSse` maintains a bounded `256`-entry ID `Set` and scoped invalidation keys (`['incidents', projectId]`, `['analyses', projectId]`, `['knowledge', projectId]`, `['dashboard', projectId]`, `['notifications']`).
- **Live Browser Measurements**: Core Web Vitals (`LCP`, `INP`, `CLS`) and Lighthouse runtime audits were **not measured** because Docker Desktop and live browser preview against a running backend were unavailable offline.
