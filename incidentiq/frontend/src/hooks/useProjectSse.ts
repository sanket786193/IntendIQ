import { useEffect, useState } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { connectProjectSse } from '@/lib/sseClient';

export interface LiveEventEntry {
  id: string;
  eventType: string;
  title: string;
  severity: string;
  occurredAt: string;
  incidentId?: string;
}

export function useProjectSse(projectId: string | null) {
  const queryClient = useQueryClient();
  const [status, setStatus] = useState<'connecting' | 'connected' | 'reconnecting' | 'disconnected'>(
    'disconnected',
  );
  const [recentEvents, setRecentEvents] = useState<LiveEventEntry[]>([]);

  useEffect(() => {
    if (!projectId) {
      setStatus('disconnected');
      setRecentEvents([]);
      return;
    }

    setRecentEvents([]);
    const seen = new Set<string>();
    let connected = false;
    const disconnect = connectProjectSse({
      projectId,
      onStatusChange: (next) => {
        setStatus(next);
        if (next === 'connected') {
          if (connected)
            void queryClient.invalidateQueries({ predicate: (q) => q.queryKey.includes(projectId) });
          connected = true;
        }
      },
      onEvent: (frame) => {
        if (frame.event === 'CONNECTED' || frame.event === 'HEARTBEAT') {
          return;
        }
        try {
          const parsed = JSON.parse(frame.data) as {
            projectId?: string;
            eventId?: string;
            eventType?: string;
            title?: string;
            severity?: string;
            occurredAt?: string;
            incidentId?: string;
          };
          if (parsed.projectId && parsed.projectId !== projectId) return;
          const id = parsed.eventId || frame.id;
          if (id) {
            if (seen.has(id)) return;
            seen.add(id);
            if (seen.size > 256) seen.delete([...seen][0]);
          }
          const evtType = parsed.eventType || frame.event;
          setRecentEvents((prev) => [
            {
              id: parsed.eventId || frame.id || crypto.randomUUID(),
              eventType: evtType,
              title: parsed.title || evtType,
              severity: parsed.severity || 'Unspecified',
              occurredAt: parsed.occurredAt || new Date().toISOString(),
              incidentId: parsed.incidentId,
            },
            ...prev.slice(0, 14),
          ]);

          if (evtType.startsWith('INCIDENT_')) {
            void queryClient.invalidateQueries({ queryKey: ['incidents', projectId] });
            void queryClient.invalidateQueries({ queryKey: ['dashboard', projectId] });
          } else if (evtType.startsWith('ANALYSIS_')) {
            void queryClient.invalidateQueries({ queryKey: ['analyses', projectId] });
            void queryClient.invalidateQueries({ queryKey: ['dashboard', projectId] });
          } else if (evtType.startsWith('KNOWLEDGE_')) {
            void queryClient.invalidateQueries({ queryKey: ['knowledge', projectId] });
            void queryClient.invalidateQueries({ queryKey: ['dashboard', projectId] });
          }
          if (
            evtType === 'NOTIFICATION_CREATED' ||
            evtType.startsWith('INCIDENT_') ||
            evtType.startsWith('ANALYSIS_')
          ) {
            void queryClient.invalidateQueries({ queryKey: ['notifications'] });
          }
        } catch {
          // Ignore malformed frame payload
        }
      },
    });

    return () => disconnect();
  }, [projectId, queryClient]);

  return { sseStatus: status, recentEvents };
}
