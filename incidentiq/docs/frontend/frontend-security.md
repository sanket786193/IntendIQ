# Frontend security

Treat all API strings as untrusted. Logs, evidence, document chunks, comments and model output render as React text. No raw HTML or model command execution is used. Notification navigation constructs local routes from resource IDs. SSE authenticates by header. Ingestion uses a separate service key header and skips user authentication. Test snapshots exclude the credential page.

The production static server runs as nginx with writable temporary paths, a same-origin API proxy, a restrictive CSP, frame denial and referrer suppression. Use HTTPS on the external proxy. Keep the public API base empty for this deployment. Browser-readable refresh storage remains exposed to any same-origin script compromise. Clipboard operations and intentional key copying remain the user's responsibility. Never put credentials in VITE_ variables. No independent penetration test was performed.
