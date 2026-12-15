import { useState } from 'react';
import { CheckCircle2, Play } from 'lucide-react';
import { apiBase } from '@/lib/apiClient';
import { logApi } from '@/lib/endpoints';
import { CodeBlock } from '@/shared/components/CodeBlock';
import { FeatureDiscoveryBanner } from '@/shared/components/FeatureDiscoveryBanner';

export function Connect({
  secret,
  project,
  service,
  onVerified,
}: {
  secret?: string;
  project: string;
  service: string;
  onVerified?: () => void;
}) {
  const [lang, setLang] = useState<'JavaScript' | 'Python' | 'Java' | 'Go'>('JavaScript');
  const [statusMsg, setStatusMsg] = useState('');
  const [verified, setVerified] = useState(false);
  const [busy, setBusy] = useState(false);

  const origin = typeof window !== 'undefined' ? window.location.origin : 'http://localhost:8080';
  const url = new URL((apiBase || '') + '/api/v1/logs/ingest', origin).href;
  const header = 'X-IncidentIQ-API-Key';

  const examples: Record<'JavaScript' | 'Python' | 'Java' | 'Go', string> = {
    JavaScript: `const response = await fetch("${url}", {
  method: "POST",
  headers: {
    "Content-Type": "application/json",
    "${header}": process.env.INCIDENTIQ_KEY,
  },
  body: JSON.stringify({
    eventId: crypto.randomUUID(),
    level: "INFO",
    message: "Service started successfully",
    occurredAt: new Date().toISOString(),
  }),
});
if (!response.ok) throw new Error("Ingestion failed: " + response.status);`,
    Python: `import os, requests, uuid, datetime
resp = requests.post(
    "${url}",
    headers={"${header}": os.environ["INCIDENTIQ_KEY"]},
    json={
        "eventId": str(uuid.uuid4()),
        "level": "INFO",
        "message": "Service started successfully",
        "occurredAt": datetime.datetime.now(datetime.timezone.utc).isoformat(),
    },
    timeout=10,
)
resp.raise_for_status()`,
    Java: `// imports: java.net.http.*, java.net.URI, java.time.Instant, java.util.UUID
var json = """
  {"eventId":"%s","level":"INFO","message":"Service started successfully","occurredAt":"%s"}
  """.formatted(UUID.randomUUID(), Instant.now());
var request = HttpRequest.newBuilder(URI.create("${url}"))
  .header("${header}", System.getenv("INCIDENTIQ_KEY"))
  .header("Content-Type", "application/json")
  .POST(HttpRequest.BodyPublishers.ofString(json))
  .build();
var response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
if (response.statusCode() >= 300) throw new IllegalStateException("Ingestion failed: " + response.statusCode());`,
    Go: `// imports: net/http, os, time, fmt, strings
now := time.Now().UTC()
body := fmt.Sprintf("{\\"eventId\\":\\"%d\\",\\"level\\":\\"INFO\\",\\"message\\":\\"Service started\\",\\"occurredAt\\":\\"%s\\"}", now.UnixNano(), now.Format(time.RFC3339Nano))
req, err := http.NewRequest("POST", "${url}", strings.NewReader(body))
if err != nil { panic(err) }
req.Header.Set("${header}", os.Getenv("INCIDENTIQ_KEY"))
req.Header.Set("Content-Type", "application/json")
res, err := (&http.Client{Timeout: 10 * time.Second}).Do(req)
if err != nil { panic(err) }
defer res.Body.Close()
if res.StatusCode >= 300 { panic(res.Status) }`,
  };

  async function sendTestLog() {
    if (!secret) return;
    setBusy(true);
    setStatusMsg('Ingesting log and verifying persistence...');
    try {
      const id = crypto.randomUUID();
      await logApi.ingestWithApiKey(secret, {
        eventId: id,
        correlationId: id,
        level: 'INFO',
        message: 'IncidentIQ connection test',
        occurredAt: new Date().toISOString(),
      });
      for (let attempt = 0; attempt < 8; attempt++) {
        const logs = await logApi.search(project, { serviceId: service, correlationId: id });
        if (logs.items.some((l) => l.serviceId === service && (l.eventId === id || l.correlationId === id))) {
          setStatusMsg('Log verified in Log Explorer');
          setVerified(true);
          onVerified?.();
          return;
        }
        await new Promise((resolve) => globalThis.setTimeout(resolve, 1000));
      }
      setStatusMsg('Ingestion accepted. Log not yet visible in query window.');
    } catch (e) {
      setStatusMsg(e instanceof Error ? e.message : 'Verification failed');
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="space-y-3 text-xs">
      <FeatureDiscoveryBanner
        storageKey="ingest"
        title="How Log Ingestion Works"
        summary="Authenticate via X-IncidentIQ-API-Key; IncidentIQ scrubs secrets, deduplicates by eventId, and commits PostgreSQL + Kafka Outbox atomically."
        docHref="/docs/log-ingestion"
        docLabel="Ingestion SDK docs"
      />
      <div>
        <h2 className="text-sm font-semibold text-fg">Connect your application</h2>
        <p className="text-muted mt-0.5">
          Store <code className="font-mono text-fg">INCIDENTIQ_KEY</code> in your server environment. Never ship ingestion keys in browser bundles.
        </p>
      </div>

      <div className="flex flex-wrap gap-1.5" role="tablist" aria-label="Language examples">
        {(['JavaScript', 'Python', 'Java', 'Go'] as const).map((k) => (
          <button
            key={k}
            type="button"
            role="tab"
            aria-selected={k === lang}
            onClick={() => setLang(k)}
            className={k === lang ? 'primary' : 'secondary'}
          >
            {k}
          </button>
        ))}
      </div>

      <CodeBlock code={examples[lang]} language={lang} caption={`Header: ${header}`} />

      {secret && (
        <div className="flex flex-wrap items-center gap-3">
          <button type="button" className="primary" disabled={busy} onClick={() => void sendTestLog()}>
            <Play className="h-3.5 w-3.5" aria-hidden="true" />
            <span>{busy ? 'Verifying...' : 'Send test log'}</span>
          </button>
          {statusMsg && (
            <span
              role="status"
              className="inline-flex items-center gap-1.5 text-xs text-muted"
            >
              {verified && <CheckCircle2 className="h-3.5 w-3.5 text-emerald-400" aria-hidden="true" />}
              <span>{statusMsg}</span>
            </span>
          )}
        </div>
      )}
    </div>
  );
}
