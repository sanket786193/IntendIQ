# IncidentIQ Release Verification Checklist (`v1.0.0-rc1`)

| Gate | Status | Evidence |
|---|---|---|
| Public landing page (`/`) implemented & branded | `PASS` | `LandingPage.tsx`, `BrandMark.tsx`, `PublicShell.tsx`, `favicon.svg` |
| Public vs authenticated routes strictly separated | `PASS` | `App.tsx`, `ProtectedRoute`, `ProjectScopeGuard`, `f5-release.test.tsx` |
| Interactive isolated demo (`/demo`) + quotas | `PASS` | `DemoWorkspaceService`, `DemoController`, `DemoWorkspacePage.tsx` |
| Developer documentation portal (`/docs/*`) & SDK snippets | `PASS` | `DocsPortalPage.tsx`, `docsContent.ts` (Java/Go/Python/Node/cURL) |
| SEO metadata, `robots.txt`, `sitemap.xml`, `noindex` on app | `PASS` | `index.html`, `robots.txt`, `sitemap.xml`, `useDocumentMeta.ts` |
| Real product screenshots stored & linked | `PASS` | `docs/assets/screenshots/*.png`, `frontend/public/screenshots/*.png` |
| Batch payload script defect (`events` -> `logs`) & k6 status checks fixed | `PASS` | `generate-incident.sh`, `generate-normal-traffic.sh`, `k6/*.js` |
| Release candidate versioning aligned (`1.0.0-rc1`) | `PASS` | `pom.xml`, `frontend/package.json`, `Dockerfile`, `CHANGELOG.md` |
| Backend Surefire + ArchUnit + repackage build | `PASS` | `mvnw clean verify -o -B -DskipITs` -> `182/182` passed, `target/incidentiq-1.0.0-rc1.jar` |
| Frontend Typecheck + Vitest + Vite build | `PASS` | `npm run typecheck; npm test; npm run build` -> `30/30` Vitest passed, `7.61s` build |
| Testcontainers ITs, live Compose, `k6`, Playwright runtime | `BLOCKED` | Host Docker Desktop daemon offline; `.spec.ts` updated & ready for Docker host |
